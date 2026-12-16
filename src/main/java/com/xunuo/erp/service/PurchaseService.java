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

/** 采购进货服务：采购单全生命周期 + 入库自动加库存 */
@Service
@RequiredArgsConstructor
public class PurchaseService {

    private final PurchaseOrderMapper orderMapper;
    private final PurchaseOrderItemMapper itemMapper;
    private final SupplierMapper supplierMapper;
    private final ProductMapper productMapper;
    private final InventoryService inventoryService;

    public Map<String, Object> list(int page, int perPage, String status) {
        LambdaQueryWrapper<PurchaseOrder> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isEmpty()) q.eq(PurchaseOrder::getStatus, status);
        q.orderByDesc(PurchaseOrder::getCreatedAt);
        Page<PurchaseOrder> p = orderMapper.selectPage(new Page<>(page, perPage), q);
        List<Map<String, Object>> data = new ArrayList<>();
        for (PurchaseOrder o : p.getRecords()) data.add(toMap(o));
        return PageUtil.page(data, p.getTotal(), page, perPage);
    }

    /** 组装订单（含供应商名与明细） */
    public Map<String, Object> toMap(PurchaseOrder o) {
        Supplier s = supplierMapper.selectById(o.getSupplierId());
        o.setSupplierName(s == null ? "" : s.getName());
        List<PurchaseOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<PurchaseOrderItem>().eq(PurchaseOrderItem::getOrderId, o.getId()));
        for (PurchaseOrderItem i : items) {
            Product p = productMapper.selectById(i.getProductId());
            i.setProductName(p == null ? "" : p.getName());
        }
        o.setItems(items);
        return DtoUtil.purchaseOrder(o);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(Map<String, Object> d) {
        Object sidObj = d.get("supplier_id");
        Long sid = toPositiveLong(sidObj);
        if (sid == null) throw ApiException.badRequest("供应商ID无效");
        if (supplierMapper.selectById(sid) == null) throw ApiException.notFound("供应商不存在");

        List<InventoryService.ValidatedItem> items = inventoryService.validateOrderItems(d.get("items"), "purchase_price");

        PurchaseOrder order = new PurchaseOrder();
        order.setOrderNo(OrderNoUtil.generate("PO"));
        order.setSupplierId(sid);
        order.setStatus("draft");
        order.setRemark(str(d.get("remark")));
        orderMapper.insert(order);

        double total = 0;
        for (InventoryService.ValidatedItem it : items) {
            double sub = it.quantity * it.unitPrice;
            total += sub;
            PurchaseOrderItem oi = new PurchaseOrderItem();
            oi.setOrderId(order.getId());
            oi.setProductId(it.product.getId());
            oi.setQuantity(it.quantity);
            oi.setUnitPrice(it.unitPrice);
            oi.setSubtotal(sub);
            itemMapper.insert(oi);
        }
        order.setTotalAmount(Math.round(total * 100) / 100.0);
        orderMapper.updateById(order);
        return toMap(order);
    }

    /** 采购入库：paid -> received，库存增加（事务，不可重复） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> receive(Long oid) {
        PurchaseOrder o = orderMapper.selectById(oid);
        if (o == null) throw ApiException.notFound("订单不存在");
        if (!"paid".equals(o.getStatus())) {
            throw ApiException.badRequest("订单状态为\"" + o.getStatus() + "\"，需先付款后才可入库");
        }
        List<PurchaseOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<PurchaseOrderItem>().eq(PurchaseOrderItem::getOrderId, oid));
        for (PurchaseOrderItem i : items) {
            inventoryService.updateInventory(i.getProductId(), i.getQuantity(), "purchase_in",
                    o.getOrderNo(), "采购入库: " + o.getOrderNo());
        }
        o.setStatus("received");
        orderMapper.updateById(o);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "入库成功");
        res.put("order", toMap(o));
        return res;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> approve(Long oid) {
        PurchaseOrder o = require(oid);
        if (!"draft".equals(o.getStatus())) throw ApiException.badRequest("只能审批草稿状态的订单");
        o.setStatus("approved");
        orderMapper.updateById(o);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "审批成功");
        res.put("order", toMap(o));
        return res;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> pay(Long oid) {
        PurchaseOrder o = require(oid);
        if (!"approved".equals(o.getStatus())) throw ApiException.badRequest("只能对已审批的订单进行付款");
        o.setStatus("paid");
        orderMapper.updateById(o);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "付款成功");
        res.put("order", toMap(o));
        return res;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchDelete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw ApiException.badRequest("请提供要删除的订单ID");
        int deleted = 0;
        for (Long oid : ids) {
            PurchaseOrder o = orderMapper.selectById(oid);
            if (o != null && ("draft".equals(o.getStatus()) || "cancelled".equals(o.getStatus()))) {
                itemMapper.delete(new LambdaQueryWrapper<PurchaseOrderItem>().eq(PurchaseOrderItem::getOrderId, oid));
                orderMapper.deleteById(oid);
                deleted++;
            }
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "成功删除" + deleted + "个订单");
        res.put("deleted", deleted);
        return res;
    }

    private PurchaseOrder require(Long oid) {
        PurchaseOrder o = orderMapper.selectById(oid);
        if (o == null) throw ApiException.notFound("订单不存在");
        return o;
    }

    private static Long toPositiveLong(Object o) {
        if (o == null || o instanceof Boolean) return null;
        try { long v = Long.parseLong(String.valueOf(o)); return v > 0 ? v : null; }
        catch (Exception e) { return null; }
    }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}
