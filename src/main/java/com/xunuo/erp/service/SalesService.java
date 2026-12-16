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

/** 销售出货服务：销售单全生命周期 + 发货自动扣库存 + 历史成本快照 */
@Service
@RequiredArgsConstructor
public class SalesService {

    private final SalesOrderMapper orderMapper;
    private final SalesOrderItemMapper itemMapper;
    private final CustomerMapper customerMapper;
    private final ProductMapper productMapper;
    private final InventoryService inventoryService;

    public Map<String, Object> list(int page, int perPage, String status) {
        LambdaQueryWrapper<SalesOrder> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isEmpty()) q.eq(SalesOrder::getStatus, status);
        q.orderByDesc(SalesOrder::getCreatedAt);
        Page<SalesOrder> p = orderMapper.selectPage(new Page<>(page, perPage), q);
        List<Map<String, Object>> data = new ArrayList<>();
        for (SalesOrder o : p.getRecords()) data.add(toMap(o));
        return PageUtil.page(data, p.getTotal(), page, perPage);
    }

    public Map<String, Object> toMap(SalesOrder o) {
        Customer c = customerMapper.selectById(o.getCustomerId());
        o.setCustomerName(c == null ? "" : c.getName());
        List<SalesOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<SalesOrderItem>().eq(SalesOrderItem::getOrderId, o.getId()));
        for (SalesOrderItem i : items) {
            Product p = productMapper.selectById(i.getProductId());
            i.setProductName(p == null ? "" : p.getName());
        }
        o.setItems(items);
        return DtoUtil.salesOrder(o);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(Map<String, Object> d) {
        Long cid = toPositiveLong(d.get("customer_id"));
        if (cid == null) throw ApiException.badRequest("客户ID无效");
        if (customerMapper.selectById(cid) == null) throw ApiException.notFound("客户不存在");

        List<InventoryService.ValidatedItem> items = inventoryService.validateOrderItems(d.get("items"), "sale_price");

        SalesOrder order = new SalesOrder();
        order.setOrderNo(OrderNoUtil.generate("SO"));
        order.setCustomerId(cid);
        order.setStatus("draft");
        order.setRemark(str(d.get("remark")));
        orderMapper.insert(order);

        double total = 0;
        for (InventoryService.ValidatedItem it : items) {
            double sub = it.quantity * it.unitPrice;
            total += sub;
            SalesOrderItem oi = new SalesOrderItem();
            oi.setOrderId(order.getId());
            oi.setProductId(it.product.getId());
            oi.setQuantity(it.quantity);
            oi.setUnitPrice(it.unitPrice);
            oi.setSubtotal(sub);
            // 历史成本快照：product.purchase_price or 0
            oi.setCostPrice(it.product.getPurchasePrice() == null ? 0 : it.product.getPurchasePrice());
            itemMapper.insert(oi);
        }
        order.setTotalAmount(Math.round(total * 100) / 100.0);
        orderMapper.updateById(order);
        return toMap(order);
    }

    /** 销售发货：collected -> shipped，库存减少（事务，库存不足整体回滚） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> ship(Long oid) {
        SalesOrder o = orderMapper.selectById(oid);
        if (o == null) throw ApiException.notFound("订单不存在");
        if (!"collected".equals(o.getStatus())) {
            throw ApiException.badRequest("订单状态为\"" + o.getStatus() + "\"，需先收款后才可发货");
        }
        List<SalesOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<SalesOrderItem>().eq(SalesOrderItem::getOrderId, oid));
        for (SalesOrderItem i : items) {
            inventoryService.updateInventory(i.getProductId(), -i.getQuantity(), "sales_out",
                    o.getOrderNo(), "销售出库: " + o.getOrderNo());
        }
        o.setStatus("shipped");
        orderMapper.updateById(o);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "发货成功");
        res.put("order", toMap(o));
        return res;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> confirm(Long oid) {
        SalesOrder o = require(oid);
        if (!"draft".equals(o.getStatus())) throw ApiException.badRequest("只能确认草稿状态的订单");
        o.setStatus("confirmed");
        orderMapper.updateById(o);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "确认成功");
        res.put("order", toMap(o));
        return res;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> collect(Long oid) {
        SalesOrder o = require(oid);
        if (!"confirmed".equals(o.getStatus())) throw ApiException.badRequest("只能对已确认的订单进行收款");
        o.setStatus("collected");
        orderMapper.updateById(o);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "收款成功");
        res.put("order", toMap(o));
        return res;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> complete(Long oid) {
        SalesOrder o = require(oid);
        if (!"shipped".equals(o.getStatus())) throw ApiException.badRequest("只能完成已发货的订单");
        o.setStatus("completed");
        orderMapper.updateById(o);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "完成成功");
        res.put("order", toMap(o));
        return res;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchDelete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw ApiException.badRequest("请提供要删除的订单ID");
        int deleted = 0;
        for (Long oid : ids) {
            SalesOrder o = orderMapper.selectById(oid);
            if (o != null && ("draft".equals(o.getStatus()) || "cancelled".equals(o.getStatus()))) {
                itemMapper.delete(new LambdaQueryWrapper<SalesOrderItem>().eq(SalesOrderItem::getOrderId, oid));
                orderMapper.deleteById(oid);
                deleted++;
            }
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "成功删除" + deleted + "个订单");
        res.put("deleted", deleted);
        return res;
    }

    private SalesOrder require(Long oid) {
        SalesOrder o = orderMapper.selectById(oid);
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
