package com.xunuo.erp.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 统计报表 Mapper：复杂聚合 SQL（MySQL 方言） */
@Mapper
public interface StatsMapper {

    /** 商品销量排行 TOP10 */
    @Select("SELECT p.name AS product_name, COALESCE(SUM(si.quantity),0) AS total_quantity, " +
            "COALESCE(SUM(si.subtotal),0) AS total_amount " +
            "FROM products p " +
            "JOIN sales_order_items si ON p.id = si.product_id " +
            "JOIN sales_orders so ON si.order_id = so.id " +
            "WHERE so.status IN ('shipped','completed') " +
            "GROUP BY p.id ORDER BY total_quantity DESC LIMIT 10")
    List<Map<String, Object>> salesRank();

    /** 销售额趋势（按日/月），用 MySQL DATE_FORMAT 分桶 */
    @Select("SELECT DATE_FORMAT(updated_at, ${fmt}) AS bucket, " +
            "COALESCE(SUM(total_amount),0) AS sales_amount, COUNT(id) AS order_count " +
            "FROM sales_orders " +
            "WHERE status IN ('shipped','completed') AND updated_at >= #{start} AND updated_at < #{end} " +
            "GROUP BY bucket ORDER BY bucket")
    List<Map<String, Object>> salesTrend(@Param("fmt") String fmt,
                                          @Param("start") LocalDateTime start,
                                          @Param("end") LocalDateTime end);

    /** 商品利润分析 */
    @Select("SELECT p.id AS product_id, p.name AS product_name, " +
            "COALESCE(SUM(si.quantity),0) AS total_quantity, " +
            "COALESCE(SUM(si.quantity*si.unit_price),0) AS sales_amount, " +
            "COALESCE(SUM(si.quantity*si.cost_price),0) AS cost_amount, " +
            "(COALESCE(SUM(si.quantity*si.unit_price),0)-COALESCE(SUM(si.quantity*si.cost_price),0)) AS profit_amount " +
            "FROM products p " +
            "JOIN sales_order_items si ON p.id = si.product_id " +
            "JOIN sales_orders so ON si.order_id = so.id " +
            "WHERE so.status IN ('shipped','completed') AND so.updated_at >= #{start} AND so.updated_at < #{end} " +
            "GROUP BY p.id ORDER BY profit_amount DESC LIMIT #{limit}")
    List<Map<String, Object>> profitProducts(@Param("start") LocalDateTime start,
                                             @Param("end") LocalDateTime end,
                                             @Param("limit") int limit);

    /** 订单利润分析 */
    @Select("SELECT so.id AS order_id, so.order_no AS order_no, c.name AS customer_name, " +
            "so.status AS status, " +
            "COALESCE(SUM(si.quantity*si.unit_price),0) AS sales_amount, " +
            "COALESCE(SUM(si.quantity*si.cost_price),0) AS cost_amount, " +
            "(COALESCE(SUM(si.quantity*si.unit_price),0)-COALESCE(SUM(si.quantity*si.cost_price),0)) AS profit_amount, " +
            "so.updated_at AS updated_at " +
            "FROM sales_orders so " +
            "JOIN customers c ON so.customer_id = c.id " +
            "JOIN sales_order_items si ON si.order_id = so.id " +
            "JOIN products p ON p.id = si.product_id " +
            "WHERE so.status IN ('shipped','completed') AND so.updated_at >= #{start} AND so.updated_at < #{end} " +
            "GROUP BY so.id ORDER BY so.updated_at DESC LIMIT #{limit}")
    List<Map<String, Object>> profitOrders(@Param("start") LocalDateTime start,
                                           @Param("end") LocalDateTime end,
                                           @Param("limit") int limit);

    /** 客户对账 */
    @Select("SELECT c.id AS customer_id, c.name AS customer_name, " +
            "COALESCE(SUM(CASE WHEN so.status IN ('shipped','completed') THEN so.total_amount ELSE 0 END),0) AS total_consumption, " +
            "COALESCE(SUM(CASE WHEN so.status IN ('collected','shipped','completed') THEN so.total_amount ELSE 0 END),0) AS collected_amount, " +
            "COALESCE(SUM(CASE WHEN so.status = 'confirmed' THEN so.total_amount ELSE 0 END),0) AS receivable_amount, " +
            "COUNT(so.id) AS order_count " +
            "FROM customers c LEFT JOIN sales_orders so ON c.id = so.customer_id " +
            "GROUP BY c.id ORDER BY total_consumption DESC LIMIT #{limit}")
    List<Map<String, Object>> customerReconciliation(@Param("limit") int limit);

    /** 供应商对账 */
    @Select("SELECT s.id AS supplier_id, s.name AS supplier_name, " +
            "COALESCE(SUM(CASE WHEN po.status = 'received' THEN po.total_amount ELSE 0 END),0) AS total_purchase, " +
            "COALESCE(SUM(CASE WHEN po.status IN ('paid','received') THEN po.total_amount ELSE 0 END),0) AS paid_amount, " +
            "COALESCE(SUM(CASE WHEN po.status = 'approved' THEN po.total_amount ELSE 0 END),0) AS payable_amount, " +
            "COUNT(po.id) AS order_count " +
            "FROM suppliers s LEFT JOIN purchase_orders po ON s.id = po.supplier_id " +
            "GROUP BY s.id ORDER BY total_purchase DESC LIMIT #{limit}")
    List<Map<String, Object>> supplierReconciliation(@Param("limit") int limit);

    /** 库存总价值 */
    @Select("SELECT COALESCE(SUM(i.quantity * p.purchase_price),0) FROM inventory i JOIN products p ON i.product_id = p.id")
    Double inventoryValue();

    /** 本月采购总额 */
    @Select("SELECT COALESCE(SUM(total_amount),0) FROM purchase_orders WHERE status='received' AND updated_at >= #{monthStart}")
    Double monthPurchase(@Param("monthStart") LocalDateTime monthStart);

    /** 本月销售总额 */
    @Select("SELECT COALESCE(SUM(total_amount),0) FROM sales_orders WHERE status='completed' AND updated_at >= #{monthStart}")
    Double monthSales(@Param("monthStart") LocalDateTime monthStart);

    /** AI sales_rank 工具数据（不限量，按销量倒序） */
    @Select("SELECT p.name AS product_name, COALESCE(SUM(si.quantity),0) AS total_quantity, " +
            "COALESCE(SUM(si.subtotal),0) AS total_amount " +
            "FROM products p JOIN sales_order_items si ON p.id = si.product_id " +
            "JOIN sales_orders so ON si.order_id = so.id " +
            "WHERE so.status IN ('shipped','completed') GROUP BY p.id " +
            "ORDER BY SUM(si.quantity) DESC LIMIT 10")
    List<Map<String, Object>> agentSalesRank();

    /** AI sales_summary 工具数据 */
    @Select("SELECT COALESCE(SUM(total_amount),0) AS sales_amount, COUNT(id) AS order_count " +
            "FROM sales_orders WHERE status IN ('shipped','completed') AND updated_at >= #{start}")
    Map<String, Object> agentSalesSummary(@Param("start") LocalDateTime start);

    /** AI inventory_summary 库存估值 */
    @Select("SELECT COALESCE(SUM(i.quantity*p.purchase_price),0) FROM inventory i JOIN products p ON i.product_id=p.id")
    Double agentInventoryValue();
}
