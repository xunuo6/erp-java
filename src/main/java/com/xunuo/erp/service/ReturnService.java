package com.xunuo.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xunuo.erp.common.ApiException;
import com.xunuo.erp.common.PageUtil;
import com.xunuo.erp.entity.*;
import com.xunuo.erp.mapper.*;
import com.xunuo.erp.util.DtoUtil;
import com.xunuo.erp.util.OrderNoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 供应商退货服务：退货出库（扣库存），完整状态机 */
@Service
@RequiredArgsConstructor
public class ReturnService {

    private final ReturnOrderMapper orderMapper;
    private final ReturnOrderItemMapper itemMapper;
    private final SupplierMapper supplierMapper;
    private final ProductMapper productMapper;
    private final com.xunuo.erp.mapper.InventoryMapper inventoryMapper;
    private final InventoryService inventoryService;

    public Map<String, Object> list(int page, int perPage, String status) {
        LambdaQueryWrapper<ReturnOrder> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isEmpty()) q.eq(ReturnOrder::getStatus, status);
        q.orderByDesc(ReturnOrder::getCreatedAt);
        Page<ReturnOrder> p = orderMapper.selectPage(new Page<>(page, perPage), q);
        List<Map<String, Object>> data = new ArrayList<>();
        for (ReturnOrder o : p.getRecords()) data.add(toMap(o));
        return PageUtil.page(data, p.getTotal(), page, perPage);
    }

    public Map<String, Object> toMap(ReturnOrder o) {
        Supplier s = supplierMapper.selectById(o.getSupplierId());
        o.setSupplierName(s == null ? "" : s.getName());
        List<ReturnOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<ReturnOrderItem>().eq(ReturnOrderItem::getOrderId, o.getId()));
        for (ReturnOrderItem i : items) {
            Product p = productMapper.selectById(i.getProductId());
            i.setProductName(p == null ? "" : p.getName());
        }
        o.setItems(items);
        return DtoUtil.returnOrder(o);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(Map<String, Object> d) {
        Object sid = d.get("supplier_id");
        if (sid == null || String.valueOf(sid).isEmpty()) throw ApiException.badRequest("请选择供应商");
        List<?> itemsData = (List<?>) d.get("items");
        if (itemsData == null || itemsData.isEmpty()) throw ApiException.badRequest("请至少添加一个退货商品");

        ReturnOrder order = new ReturnOrder();
        order.setOrderNo(OrderNoUtil.generate("RO"));
        order.setSupplierId(Long.valueOf(String.valueOf(sid)));
        order.setStatus("draft");
        order.setRemark(str(d.get("remark")));
        orderMapper.insert(order);

        double total = 0;
        for (Object obj : itemsData) {
            Map<String, Object> item = (Map<String, Object>) obj;
            int qty = parseInt(item.get("quantity"), 0);
            double price = parseDouble(item.get("unit_price"), 0);
            if (qty <= 0) throw ApiException.badRequest("退货数量必须大于0");
            double sub = qty * price;
            total += sub;
            ReturnOrderItem ri = new ReturnOrderItem();
            ri.setOrderId(order.getId());
            ri.setProductId(Long.valueOf(String.valueOf(item.get("product_id"))));
            ri.setQuantity(qty);
            ri.setUnitPrice(price);
            ri.setSubtotal(sub);
            itemMapper.insert(ri);
        }
        order.setTotalAmount(total);
        orderMapper.updateById(order);
        return toMap(order);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> transition(Long oid, String action) {
        ReturnOrder o = orderMapper.selectById(oid);
        if (o == null) throw ApiException.notFound("退货单不存在");
        String cur = o.getStatus();
        switch (action) {
            case "submit":
                if (!"draft".equals(cur)) throw ApiException.badRequest("只有草稿状态的退货单才能提交");
                o.setStatus("submitted"); break;
            case "approve":
                if (!"submitted".equals(cur)) throw ApiException.badRequest("只有已申请状态的退货单才能审核");
                o.setStatus("approved"); break;
            case "return":
                if (!"approved".equals(cur)) throw ApiException.badRequest("只有已审核状态的退货单才能退货出库");
                doReturnOut(o); break;
            case "refund":
                if (!"returned".equals(cur)) throw ApiException.badRequest("只有已退货状态的退货单才能退款");
                o.setStatus("refunded"); break;
            case "complete":
                if (!"refunded".equals(cur)) throw ApiException.badRequest("只有已退款状态的退货单才能完成");
                o.setStatus("completed"); break;
            case "cancel":
                if ("completed".equals(cur) || "cancelled".equals(cur)) throw ApiException.badRequest("已完成/已取消的退货单无法取消");
                o.setStatus("cancelled"); break;
            default: throw ApiException.badRequest("未知操作");
        }
        orderMapper.updateById(o);
        return toMap(o);
    }

    private void doReturnOut(ReturnOrder o) {
        List<ReturnOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<ReturnOrderItem>().eq(ReturnOrderItem::getOrderId, o.getId()));
        // 先逐项校验库存充足（对应 Python 前置校验）
        for (ReturnOrderItem i : items) {
            com.xunuo.erp.entity.Inventory inv = inventoryMapper.selectOne(
                    new LambdaQueryWrapper<com.xunuo.erp.entity.Inventory>().eq(com.xunuo.erp.entity.Inventory::getProductId, i.getProductId()));
            Product p = productMapper.selectById(i.getProductId());
            String pname = p == null ? "?" : p.getName();
            int qty = inv == null ? 0 : (inv.getQuantity() == null ? 0 : inv.getQuantity());
            if (inv == null) throw ApiException.badRequest("商品 " + pname + " 无库存记录");
            if (qty < i.getQuantity()) throw ApiException.badRequest("商品 " + pname + " 库存不足 (当前:" + qty + ", 退货:" + i.getQuantity() + ")");
        }
        for (ReturnOrderItem i : items) {
            inventoryService.updateInventory(i.getProductId(), -i.getQuantity(), "return_out",
                    o.getOrderNo(), "退货出库: " + o.getOrderNo());
        }
        o.setStatus("returned");
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchDelete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw ApiException.badRequest("请提供要删除的订单ID");
        int deleted = 0;
        for (Long oid : ids) {
            ReturnOrder o = orderMapper.selectById(oid);
            if (o != null && ("draft".equals(o.getStatus()) || "cancelled".equals(o.getStatus()))) {
                itemMapper.delete(new LambdaQueryWrapper<ReturnOrderItem>().eq(ReturnOrderItem::getOrderId, oid));
                orderMapper.deleteById(oid);
                deleted++;
            }
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "成功删除" + deleted + "个订单");
        res.put("deleted", deleted);
        return res;
    }

    private static int parseInt(Object o, int def) { try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; } }
    private static double parseDouble(Object o, double def) { try { return Double.parseDouble(String.valueOf(o)); } catch (Exception e) { return def; } }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}
