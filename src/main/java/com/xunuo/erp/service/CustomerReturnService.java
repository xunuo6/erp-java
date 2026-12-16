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

/** 客户退货服务：退货入库（回补库存），完整状态机 */
@Service
@RequiredArgsConstructor
public class CustomerReturnService {

    private final CustomerReturnOrderMapper orderMapper;
    private final CustomerReturnOrderItemMapper itemMapper;
    private final CustomerMapper customerMapper;
    private final ProductMapper productMapper;
    private final InventoryService inventoryService;

    public Map<String, Object> list(int page, int perPage, String status) {
        LambdaQueryWrapper<CustomerReturnOrder> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isEmpty()) q.eq(CustomerReturnOrder::getStatus, status);
        q.orderByDesc(CustomerReturnOrder::getCreatedAt);
        Page<CustomerReturnOrder> p = orderMapper.selectPage(new Page<>(page, perPage), q);
        List<Map<String, Object>> data = new ArrayList<>();
        for (CustomerReturnOrder o : p.getRecords()) data.add(toMap(o));
        return PageUtil.page(data, p.getTotal(), page, perPage);
    }

    public Map<String, Object> toMap(CustomerReturnOrder o) {
        Customer c = customerMapper.selectById(o.getCustomerId());
        o.setCustomerName(c == null ? "" : c.getName());
        List<CustomerReturnOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<CustomerReturnOrderItem>().eq(CustomerReturnOrderItem::getOrderId, o.getId()));
        for (CustomerReturnOrderItem i : items) {
            Product p = productMapper.selectById(i.getProductId());
            i.setProductName(p == null ? "" : p.getName());
        }
        o.setItems(items);
        return DtoUtil.customerReturnOrder(o);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(Map<String, Object> d) {
        Object cid = d.get("customer_id");
        if (cid == null || String.valueOf(cid).isEmpty()) throw ApiException.badRequest("请选择客户");
        List<?> itemsData = (List<?>) d.get("items");
        if (itemsData == null || itemsData.isEmpty()) throw ApiException.badRequest("请至少添加一个退货商品");

        CustomerReturnOrder order = new CustomerReturnOrder();
        order.setOrderNo(OrderNoUtil.generate("CR"));
        order.setCustomerId(Long.valueOf(String.valueOf(cid)));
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
            CustomerReturnOrderItem ri = new CustomerReturnOrderItem();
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
        CustomerReturnOrder o = orderMapper.selectById(oid);
        if (o == null) throw ApiException.notFound("退货单不存在");
        String cur = o.getStatus();
        switch (action) {
            case "submit":
                if (!"draft".equals(cur)) throw ApiException.badRequest("只有草稿状态才能提交");
                o.setStatus("submitted"); break;
            case "approve":
                if (!"submitted".equals(cur)) throw ApiException.badRequest("只有已申请的退货单才能审核");
                o.setStatus("approved"); break;
            case "receive":
                if (!"approved".equals(cur)) throw ApiException.badRequest("只有已审核的退货单才能收货");
                doReceive(o); break;
            case "refund":
                if (!"received".equals(cur)) throw ApiException.badRequest("只有已收货的退货单才能退款");
                o.setStatus("refunded"); break;
            case "complete":
                if (!"refunded".equals(cur)) throw ApiException.badRequest("只有已退款的退货单才能完成");
                o.setStatus("completed"); break;
            case "cancel":
                if ("completed".equals(cur) || "cancelled".equals(cur)) throw ApiException.badRequest("已完成/已取消的退货单无法取消");
                o.setStatus("cancelled"); break;
            default: throw ApiException.badRequest("未知操作");
        }
        orderMapper.updateById(o);
        return toMap(o);
    }

    private void doReceive(CustomerReturnOrder o) {
        List<CustomerReturnOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<CustomerReturnOrderItem>().eq(CustomerReturnOrderItem::getOrderId, o.getId()));
        for (CustomerReturnOrderItem i : items) {
            inventoryService.updateInventory(i.getProductId(), i.getQuantity(), "sales_return_in",
                    "客户退货入库 CR-" + o.getOrderNo(), "客户退货入库");
        }
        o.setStatus("received");
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchDelete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw ApiException.badRequest("请提供要删除的订单ID");
        int deleted = 0;
        for (Long oid : ids) {
            CustomerReturnOrder o = orderMapper.selectById(oid);
            if (o != null && ("draft".equals(o.getStatus()) || "cancelled".equals(o.getStatus()))) {
                itemMapper.delete(new LambdaQueryWrapper<CustomerReturnOrderItem>().eq(CustomerReturnOrderItem::getOrderId, oid));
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
