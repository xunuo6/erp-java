package com.xunuo.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.xunuo.erp.common.ApiException;
import com.xunuo.erp.entity.*;
import com.xunuo.erp.mapper.*;
import com.xunuo.erp.util.DtoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 库存核心服务：对应 Python 版 update_inventory / get_stock_alerts / validate_order_items
 * 所有库存变动都必须经过 updateInventory，并由调用方 Service 用 @Transactional 包裹保证原子性。
 */
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryMapper inventoryMapper;
    private final ProductMapper productMapper;
    private final InventoryLogMapper logMapper;
    private final SupplierMapper supplierMapper;
    private final PurchaseOrderMapper purchaseOrderMapper;
    private final PurchaseOrderItemMapper purchaseItemMapper;

    /**
     * 核心：库存自动同步（对应 Python update_inventory）
     * 成功返回 true；库存不足或商品不存在抛出 ApiException（触发事务回滚）
     */
    public boolean updateInventory(Long productId, int changeQty, String changeType, String refNo, String remark) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw ApiException.badRequest("商品不存在");
        }
        Inventory inv = inventoryMapper.selectOne(
                new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, productId));
        if (inv == null) {
            inv = new Inventory();
            inv.setProductId(productId);
            inv.setQuantity(0);
            inventoryMapper.insert(inv);
        }
        int before = inv.getQuantity() == null ? 0 : inv.getQuantity();
        if (changeQty < 0 && before + changeQty < 0) {
            throw ApiException.badRequest("商品[" + product.getName() + "]库存不足！当前库存: " + before + ", 需要: " + Math.abs(changeQty));
        }
        int after = before + changeQty;
        inv.setQuantity(after);
        inventoryMapper.updateById(inv);

        InventoryLog log = new InventoryLog();
        log.setProductId(productId);
        log.setChangeType(changeType);
        log.setChangeQuantity(changeQty);
        log.setBeforeQuantity(before);
        log.setAfterQuantity(after);
        log.setReferenceNo(refNo);
        log.setRemark(remark);
        logMapper.insert(log);
        return true;
    }

    /** 库存预警（对应 Python get_stock_alerts） */
    public List<Map<String, Object>> getStockAlerts() {
        List<Product> products = productMapper.selectList(null);
        List<Map<String, Object>> alerts = new ArrayList<>();
        for (Product p : products) {
            Inventory inv = inventoryMapper.selectOne(
                    new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, p.getId()));
            int qty = inv == null ? 0 : (inv.getQuantity() == null ? 0 : inv.getQuantity());
            int safety = p.getSafetyStock() == null ? 0 : p.getSafetyStock();
            if (inv == null || inv.getQuantity() == null || qty <= safety) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("product_id", p.getId());
                m.put("product_name", p.getName());
                m.put("product_code", p.getCode());
                m.put("current_stock", qty);
                m.put("safety_stock", safety);
                m.put("gap", safety - qty);
                m.put("level", qty == 0 ? "严重" : "预警");
                alerts.add(m);
            }
        }
        alerts.sort((a, b) -> String.valueOf(a.get("product_name")).compareTo(String.valueOf(b.get("product_name"))));
        return alerts;
    }

    /** 退货可用库存：有库存商品 + 自动匹配供应商（对应 returnable_inventory） */
    public List<Map<String, Object>> returnable() {
        List<Inventory> withStock = inventoryMapper.selectList(
                new LambdaQueryWrapper<Inventory>().gt(Inventory::getQuantity, 0));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Inventory inv : withStock) {
            Product p = productMapper.selectById(inv.getProductId());
            if (p == null) continue;
            Long supplierId = null;
            String supplierName = "";
            if (p.getManufacturer() != null && !p.getManufacturer().isEmpty()) {
                Supplier s = supplierMapper.selectOne(
                        new LambdaQueryWrapper<Supplier>().eq(Supplier::getName, p.getManufacturer()));
                if (s != null) { supplierId = s.getId(); supplierName = s.getName(); }
            }
            if (supplierId == null) {
                // 兜底：查最近一次已收货采购记录
                List<PurchaseOrder> pos = purchaseOrderMapper.selectList(
                        new LambdaQueryWrapper<PurchaseOrder>().eq(PurchaseOrder::getStatus, "received")
                                .orderByDesc(PurchaseOrder::getCreatedAt));
                for (PurchaseOrder po : pos) {
                    Long cnt = purchaseItemMapper.selectCount(
                            new LambdaQueryWrapper<PurchaseOrderItem>()
                                    .eq(PurchaseOrderItem::getOrderId, po.getId())
                                    .eq(PurchaseOrderItem::getProductId, p.getId()));
                    if (cnt != null && cnt > 0) {
                        supplierId = po.getSupplierId();
                        Supplier s = supplierMapper.selectById(supplierId);
                        supplierName = s == null ? "" : s.getName();
                        break;
                    }
                }
            }
            Map<String, Object> item = DtoUtil.product(p, inv);
            item.put("supplier_id", supplierId);
            item.put("supplier_name", supplierName);
            result.add(item);
        }
        result.sort((a, b) -> String.valueOf(a.get("code")).compareTo(String.valueOf(b.get("code"))));
        return result;
    }

    /** 库存盘点调整（对应 adjust_inventory）：quantity 是目标绝对值 */
    @Transactional(rollbackFor = Exception.class)
    public void adjust(Long productId, int newQty, String remark) {
        Inventory inv = inventoryMapper.selectOne(
                new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, productId));
        if (inv == null) throw ApiException.notFound("库存记录不存在");
        int change = newQty - (inv.getQuantity() == null ? 0 : inv.getQuantity());
        if (change == 0) return;
        String ref = "ADJ" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        updateInventory(productId, change, "adjust", ref, remark == null || remark.isEmpty() ? "手动盘点调整" : remark);
    }

    /**
     * 订单明细校验（对应 validate_order_items）
     * rawItems: List<Map>，defaultPriceField: purchase_price 或 sale_price
     * 返回校验后的 ValidatedItem 列表；任何一条非法抛 ApiException(400)
     */
    public List<ValidatedItem> validateOrderItems(Object rawItems, String defaultPriceField) {
        if (!(rawItems instanceof List) || ((List<?>) rawItems).isEmpty()) {
            throw ApiException.badRequest("订单至少需要一条商品明细");
        }
        List<?> list = (List<?>) rawItems;
        List<ValidatedItem> validated = new ArrayList<>();
        int index = 0;
        for (Object obj : list) {
            index++;
            if (!(obj instanceof Map)) throw ApiException.badRequest("第" + index + "条商品明细格式错误");
            Map<?, ?> item = (Map<?, ?>) obj;
            Object pidObj = item.get("product_id");
            Object qtyObj = item.get("quantity");
            Long productId = toPositiveLong(pidObj);
            if (productId == null) throw ApiException.badRequest("第" + index + "条商品明细的商品ID无效");
            Integer quantity = toPositiveInt(qtyObj);
            if (quantity == null) throw ApiException.badRequest("第" + index + "条商品明细数量必须为正整数");
            Product product = productMapper.selectById(productId);
            if (product == null) throw ApiException.badRequest("商品ID " + productId + " 不存在");
            Object rawPrice = item.get("unit_price");
            if (rawPrice == null) {
                rawPrice = "purchase_price".equals(defaultPriceField) ? product.getPurchasePrice() : product.getSalePrice();
            }
            double unitPrice;
            try { unitPrice = Double.parseDouble(String.valueOf(rawPrice)); }
            catch (Exception e) { throw ApiException.badRequest("第" + index + "条商品明细单价无效"); }
            if (Double.isNaN(unitPrice) || Double.isInfinite(unitPrice) || unitPrice < 0) {
                throw ApiException.badRequest("第" + index + "条商品明细单价必须是大于等于0的有效数字");
            }
            validated.add(new ValidatedItem(product, quantity, unitPrice));
        }
        return validated;
    }

    private Long toPositiveLong(Object o) {
        if (o == null || o instanceof Boolean) return null;
        try {
            long v = Long.parseLong(String.valueOf(o));
            return v > 0 ? v : null;
        } catch (Exception e) { return null; }
    }

    private Integer toPositiveInt(Object o) {
        if (o == null || o instanceof Boolean) return null;
        try {
            // 拒绝小数：3.5 应视为无效
            String s = String.valueOf(o);
            if (s.contains(".")) return null;
            int v = Integer.parseInt(s);
            return v > 0 ? v : null;
        } catch (Exception e) { return null; }
    }

    /** 校验后的明细项 */
    public static class ValidatedItem {
        public final Product product;
        public final int quantity;
        public final double unitPrice;
        public ValidatedItem(Product product, int quantity, double unitPrice) {
            this.product = product;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }
    }
}
