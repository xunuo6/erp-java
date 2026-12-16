package com.xunuo.erp.util;

import com.xunuo.erp.entity.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DTO 转换工具：把实体转换为与 Python 版 to_dict() 完全一致的 Map 结构。
 * 字段名使用下划线，日期格式化保持一致，保证前端零改动。
 */
public final class DtoUtil {

    private static final DateTimeFormatter FMT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter FMT_SEC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private DtoUtil() {}

    private static String fmt(LocalDateTime t, DateTimeFormatter f) {
        return t == null ? "" : t.format(f);
    }

    private static double round2(Double v) {
        if (v == null) return 0.0;
        return Math.round(v * 100.0) / 100.0;
    }

    public static Map<String, Object> supplier(Supplier s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("name", s.getName());
        m.put("contact_person", nvl(s.getContactPerson()));
        m.put("phone", nvl(s.getPhone()));
        m.put("email", nvl(s.getEmail()));
        m.put("address", nvl(s.getAddress()));
        m.put("rating", s.getRating());
        m.put("cooperation_history", nvl(s.getCooperationHistory()));
        m.put("created_at", fmt(s.getCreatedAt(), FMT_MIN));
        return m;
    }

    public static Map<String, Object> customer(Customer c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("contact_person", nvl(c.getContactPerson()));
        m.put("phone", nvl(c.getPhone()));
        m.put("email", nvl(c.getEmail()));
        m.put("address", nvl(c.getAddress()));
        m.put("region", nvl(c.getRegion()));
        m.put("created_at", fmt(c.getCreatedAt(), FMT_MIN));
        return m;
    }

    /** 商品：inv 为对应库存记录（可为 null） */
    public static Map<String, Object> product(Product p, Inventory inv) {
        int stock = inv == null ? 0 : (inv.getQuantity() == null ? 0 : inv.getQuantity());
        double pp = p.getPurchasePrice() == null ? 0 : p.getPurchasePrice();
        int safety = p.getSafetyStock() == null ? 0 : p.getSafetyStock();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("code", p.getCode());
        m.put("name", p.getName());
        m.put("category", nvl(p.getCategory()));
        m.put("model", nvl(p.getModel()));
        m.put("manufacturer", nvl(p.getManufacturer()));
        m.put("unit", nvl(p.getUnit()));
        m.put("purchase_price", pp);
        m.put("sale_price", p.getSalePrice() == null ? 0 : p.getSalePrice());
        m.put("safety_stock", safety);
        m.put("current_stock", stock);
        m.put("inventory_value", round2(stock * pp));
        m.put("stock_status", stockStatus(stock, safety));
        m.put("created_at", fmt(p.getCreatedAt(), FMT_MIN));
        return m;
    }

    /** 库存状态：与 Python Product._stock_status 一致 */
    public static String stockStatus(int stock, int safety) {
        if (stock == 0) return "缺货";
        if (stock <= safety) return "预警";
        if (stock <= safety * 2) return "偏低";
        return "正常";
    }

    public static Map<String, Object> inventory(Inventory inv) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", inv.getId());
        m.put("product_id", inv.getProductId());
        m.put("quantity", inv.getQuantity());
        m.put("updated_at", fmt(inv.getUpdatedAt(), FMT_SEC));
        return m;
    }

    public static Map<String, Object> inventoryLog(InventoryLog log) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", log.getId());
        m.put("product_id", log.getProductId());
        m.put("product_name", nvl(log.getProductName()));
        m.put("change_type", nvl(log.getChangeType()));
        m.put("change_quantity", log.getChangeQuantity());
        m.put("before_quantity", log.getBeforeQuantity());
        m.put("after_quantity", log.getAfterQuantity());
        m.put("reference_no", nvl(log.getReferenceNo()));
        m.put("remark", nvl(log.getRemark()));
        m.put("created_at", fmt(log.getCreatedAt(), FMT_SEC));
        return m;
    }

    public static Map<String, Object> purchaseItem(PurchaseOrderItem i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("order_id", i.getOrderId());
        m.put("product_id", i.getProductId());
        m.put("product_name", nvl(i.getProductName()));
        m.put("quantity", i.getQuantity());
        m.put("unit_price", i.getUnitPrice());
        m.put("subtotal", i.getSubtotal() != null ? i.getSubtotal() : (i.getQuantity() * nullTo0(i.getUnitPrice())));
        return m;
    }

    public static Map<String, Object> purchaseOrder(PurchaseOrder o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("order_no", o.getOrderNo());
        m.put("supplier_id", o.getSupplierId());
        m.put("supplier_name", nvl(o.getSupplierName()));
        m.put("status", o.getStatus());
        m.put("total_amount", o.getTotalAmount());
        m.put("remark", nvl(o.getRemark()));
        List<Map<String, Object>> items = new ArrayList<>();
        if (o.getItems() != null) for (PurchaseOrderItem i : o.getItems()) items.add(purchaseItem(i));
        m.put("items", items);
        m.put("created_at", fmt(o.getCreatedAt(), FMT_MIN));
        m.put("updated_at", fmt(o.getUpdatedAt(), FMT_MIN));
        return m;
    }

    public static Map<String, Object> salesItem(SalesOrderItem i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("order_id", i.getOrderId());
        m.put("product_id", i.getProductId());
        m.put("product_name", nvl(i.getProductName()));
        m.put("quantity", i.getQuantity());
        m.put("unit_price", i.getUnitPrice());
        m.put("subtotal", i.getSubtotal() != null ? i.getSubtotal() : (i.getQuantity() * nullTo0(i.getUnitPrice())));
        m.put("cost_price", i.getCostPrice());
        return m;
    }

    public static Map<String, Object> salesOrder(SalesOrder o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("order_no", o.getOrderNo());
        m.put("customer_id", o.getCustomerId());
        m.put("customer_name", nvl(o.getCustomerName()));
        m.put("status", o.getStatus());
        m.put("total_amount", o.getTotalAmount());
        m.put("remark", nvl(o.getRemark()));
        List<Map<String, Object>> items = new ArrayList<>();
        if (o.getItems() != null) for (SalesOrderItem i : o.getItems()) items.add(salesItem(i));
        m.put("items", items);
        m.put("created_at", fmt(o.getCreatedAt(), FMT_MIN));
        m.put("updated_at", fmt(o.getUpdatedAt(), FMT_MIN));
        return m;
    }

    public static Map<String, Object> returnItem(ReturnOrderItem i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("order_id", i.getOrderId());
        m.put("product_id", i.getProductId());
        m.put("product_name", nvl(i.getProductName()));
        m.put("quantity", i.getQuantity());
        m.put("unit_price", i.getUnitPrice());
        m.put("subtotal", i.getSubtotal() != null ? i.getSubtotal() : (i.getQuantity() * nullTo0(i.getUnitPrice())));
        return m;
    }

    public static Map<String, Object> returnOrder(ReturnOrder o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("order_no", o.getOrderNo());
        m.put("supplier_id", o.getSupplierId());
        m.put("supplier_name", nvl(o.getSupplierName()));
        m.put("status", o.getStatus());
        m.put("total_amount", o.getTotalAmount());
        m.put("remark", nvl(o.getRemark()));
        m.put("created_at", fmt(o.getCreatedAt(), FMT_SEC));
        m.put("updated_at", fmt(o.getUpdatedAt(), FMT_SEC));
        List<Map<String, Object>> items = new ArrayList<>();
        if (o.getItems() != null) for (ReturnOrderItem i : o.getItems()) items.add(returnItem(i));
        m.put("items", items);
        return m;
    }

    public static Map<String, Object> customerReturnItem(CustomerReturnOrderItem i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("order_id", i.getOrderId());
        m.put("product_id", i.getProductId());
        m.put("product_name", nvl(i.getProductName()));
        m.put("quantity", i.getQuantity());
        m.put("unit_price", i.getUnitPrice());
        m.put("subtotal", i.getSubtotal() != null ? i.getSubtotal() : (i.getQuantity() * nullTo0(i.getUnitPrice())));
        return m;
    }

    public static Map<String, Object> customerReturnOrder(CustomerReturnOrder o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("order_no", o.getOrderNo());
        m.put("customer_id", o.getCustomerId());
        m.put("customer_name", nvl(o.getCustomerName()));
        m.put("status", o.getStatus());
        m.put("total_amount", o.getTotalAmount());
        m.put("remark", nvl(o.getRemark()));
        m.put("created_at", fmt(o.getCreatedAt(), FMT_SEC));
        m.put("updated_at", fmt(o.getUpdatedAt(), FMT_SEC));
        List<Map<String, Object>> items = new ArrayList<>();
        if (o.getItems() != null) for (CustomerReturnOrderItem i : o.getItems()) items.add(customerReturnItem(i));
        m.put("items", items);
        return m;
    }

    public static Map<String, Object> damage(DamageReport r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("report_no", r.getReportNo());
        m.put("product_id", r.getProductId());
        m.put("product_name", nvl(r.getProductName()));
        m.put("product_code", nvl(r.getProductCode()));
        m.put("quantity", r.getQuantity());
        m.put("reason", nvl(r.getReason()));
        m.put("remark", nvl(r.getRemark()));
        m.put("status", r.getStatus());
        m.put("loss_amount", r.getLossAmount());
        m.put("created_at", fmt(r.getCreatedAt(), FMT_MIN));
        m.put("updated_at", fmt(r.getUpdatedAt(), FMT_MIN));
        return m;
    }

    public static Map<String, Object> overflow(OverflowReport r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("report_no", r.getReportNo());
        m.put("product_id", r.getProductId());
        m.put("product_name", nvl(r.getProductName()));
        m.put("product_code", nvl(r.getProductCode()));
        m.put("quantity", r.getQuantity());
        m.put("reason", nvl(r.getReason()));
        m.put("remark", nvl(r.getRemark()));
        m.put("status", r.getStatus());
        m.put("amount", r.getAmount());
        m.put("created_at", fmt(r.getCreatedAt(), FMT_MIN));
        m.put("updated_at", fmt(r.getUpdatedAt(), FMT_MIN));
        return m;
    }

    private static String nvl(String s) { return s == null ? "" : s; }
    private static double nullTo0(Double d) { return d == null ? 0 : d; }
}
