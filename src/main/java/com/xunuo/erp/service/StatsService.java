package com.xunuo.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.xunuo.erp.common.ApiException;
import com.xunuo.erp.entity.*;
import com.xunuo.erp.mapper.*;
import com.xunuo.erp.util.DtoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** 统计报表服务：仪表盘 + 6 个统计端点（对应 Python 版 stats / reconciliation / dashboard） */
@Service
@RequiredArgsConstructor
public class StatsService {

    private final StatsMapper statsMapper;
    private final ProductMapper productMapper;
    private final SupplierMapper supplierMapper;
    private final CustomerMapper customerMapper;
    private final PurchaseOrderMapper purchaseOrderMapper;
    private final SalesOrderMapper salesOrderMapper;
    private final InventoryService inventoryService;
    private final PurchaseService purchaseService;
    private final SalesService salesService;

    /** 仪表盘 */
    public Map<String, Object> dashboard() {
        long totalProducts = productMapper.selectCount(null);
        long totalSuppliers = supplierMapper.selectCount(null);
        long totalCustomers = customerMapper.selectCount(null);

        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        double invValue = nullTo0(statsMapper.inventoryValue());
        double monthPurchase = nullTo0(statsMapper.monthPurchase(monthStart));
        double monthSales = nullTo0(statsMapper.monthSales(monthStart));
        List<Map<String, Object>> alerts = inventoryService.getStockAlerts();

        List<PurchaseOrder> recentPO = purchaseOrderMapper.selectList(
                new LambdaQueryWrapper<PurchaseOrder>().orderByDesc(PurchaseOrder::getCreatedAt).last("LIMIT 5"));
        List<SalesOrder> recentSO = salesOrderMapper.selectList(
                new LambdaQueryWrapper<SalesOrder>().orderByDesc(SalesOrder::getCreatedAt).last("LIMIT 5"));
        List<Map<String, Object>> poList = new ArrayList<>();
        for (PurchaseOrder o : recentPO) poList.add(purchaseService.toMap(o));
        List<Map<String, Object>> soList = new ArrayList<>();
        for (SalesOrder o : recentSO) soList.add(salesService.toMap(o));

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total_products", totalProducts);
        summary.put("total_suppliers", totalSuppliers);
        summary.put("total_customers", totalCustomers);
        summary.put("total_inventory_value", round2(invValue));
        summary.put("month_purchase", round2(monthPurchase));
        summary.put("month_sales", round2(monthSales));
        summary.put("alert_count", alerts.size());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("summary", summary);
        res.put("alerts", alerts);
        res.put("recent_purchase", poList);
        res.put("recent_sales", soList);
        return res;
    }

    /** 销量排行 */
    public List<Map<String, Object>> salesRank() {
        List<Map<String, Object>> rows = statsMapper.salesRank();
        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("product_name", r.get("product_name"));
            m.put("total_quantity", ((Number) r.get("total_quantity")).longValue());
            m.put("total_amount", round2(toDouble(r.get("total_amount"))));
            res.add(m);
        }
        return res;
    }

    /** 销售趋势 day/month */
    public Map<String, Object> salesTrend(String period, String startStr, String endStr) {
        if (!"month".equals(period)) period = "day";
        List<String> labels = new ArrayList<>();
        LocalDateTime start, end;
        String fmt;
        if ("month".equals(period)) {
            YearMonth endYM = parseYM(endStr) != null ? parseYM(endStr) : YearMonth.now();
            YearMonth startYM = parseYM(startStr) != null ? parseYM(startStr) : endYM.minusMonths(11);
            YearMonth cur = startYM;
            while (!cur.isAfter(endYM)) { labels.add(cur.toString()); cur = cur.plusMonths(1); }
            start = startYM.atDay(1).atStartOfDay();
            end = endYM.plusMonths(1).atDay(1).atStartOfDay();
            fmt = "'%Y-%m'";
        } else {
            LocalDate endLD = parseDate(endStr) != null ? parseDate(endStr) : LocalDate.now();
            LocalDate startLD = parseDate(startStr) != null ? parseDate(startStr) : endLD.minusDays(29);
            LocalDate cur = startLD;
            while (!cur.isAfter(endLD)) { labels.add(cur.toString()); cur = cur.plusDays(1); }
            start = startLD.atStartOfDay();
            end = endLD.plusDays(1).atStartOfDay();
            fmt = "'%Y-%m-%d'";
        }
        List<Map<String, Object>> rows = statsMapper.salesTrend(fmt, start, end);
        Map<String, Map<String, Object>> map = new HashMap<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> v = new HashMap<>();
            v.put("sales_amount", toDouble(r.get("sales_amount")));
            v.put("order_count", ((Number) r.get("order_count")).longValue());
            map.put(String.valueOf(r.get("bucket")), v);
        }
        List<Map<String, Object>> data = new ArrayList<>();
        for (String label : labels) {
            Map<String, Object> v = map.get(label);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", label);
            m.put("sales_amount", round2(v == null ? 0 : toDouble(v.get("sales_amount"))));
            m.put("order_count", v == null ? 0 : ((Number) v.get("order_count")).longValue());
            data.add(m);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("period", period);
        res.put("start_date", labels.isEmpty() ? "" : labels.get(0));
        res.put("end_date", labels.isEmpty() ? "" : labels.get(labels.size() - 1));
        res.put("data", data);
        return res;
    }

    /** 商品利润 */
    public List<Map<String, Object>> profitProducts(int limit, String startStr, String endStr) {
        limit = Math.max(1, Math.min(limit, 50));
        DateRange range = dateRange(startStr, endStr, 90);
        List<Map<String, Object>> rows = statsMapper.profitProducts(range.start, range.end, limit);
        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> r : rows) res.add(profitMap(r, false));
        return res;
    }

    /** 订单利润 */
    public List<Map<String, Object>> profitOrders(int limit, String startStr, String endStr) {
        limit = Math.max(1, Math.min(limit, 50));
        DateRange range = dateRange(startStr, endStr, 90);
        List<Map<String, Object>> rows = statsMapper.profitOrders(range.start, range.end, limit);
        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = profitMap(r, true);
            Object ua = r.get("updated_at");
            m.put("updated_at", ua == null ? "" : fmtMin((LocalDateTime) ua));
            // 保持字段顺序：重建
            Map<String, Object> ordered = new LinkedHashMap<>();
            ordered.put("order_id", m.get("order_id"));
            ordered.put("order_no", m.get("order_no"));
            ordered.put("customer_name", m.get("customer_name"));
            ordered.put("status", m.get("status"));
            ordered.put("sales_amount", m.get("sales_amount"));
            ordered.put("cost_amount", m.get("cost_amount"));
            ordered.put("profit_amount", m.get("profit_amount"));
            ordered.put("profit_rate", m.get("profit_rate"));
            ordered.put("updated_at", m.get("updated_at"));
            res.add(ordered);
        }
        return res;
    }

    private Map<String, Object> profitMap(Map<String, Object> r, boolean isOrder) {
        double sales = toDouble(r.get("sales_amount"));
        double cost = toDouble(r.get("cost_amount"));
        double profit = toDouble(r.get("profit_amount"));
        Map<String, Object> m = new LinkedHashMap<>();
        if (isOrder) {
            m.put("order_id", ((Number) r.get("order_id")).longValue());
            m.put("order_no", r.get("order_no"));
            m.put("customer_name", r.get("customer_name"));
            m.put("status", r.get("status"));
        } else {
            m.put("product_id", ((Number) r.get("product_id")).longValue());
            m.put("product_name", r.get("product_name"));
            m.put("total_quantity", ((Number) r.get("total_quantity")).longValue());
        }
        m.put("sales_amount", round2(sales));
        m.put("cost_amount", round2(cost));
        m.put("profit_amount", round2(profit));
        m.put("profit_rate", profitRate(profit, sales));
        return m;
    }

    /** 客户对账 */
    public List<Map<String, Object>> customerReconciliation(int limit) {
        limit = Math.max(1, Math.min(limit, 100));
        List<Map<String, Object>> rows = statsMapper.customerReconciliation(limit);
        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("customer_id", ((Number) r.get("customer_id")).longValue());
            m.put("customer_name", r.get("customer_name"));
            m.put("total_consumption", round2(toDouble(r.get("total_consumption"))));
            m.put("collected_amount", round2(toDouble(r.get("collected_amount"))));
            m.put("receivable_amount", round2(toDouble(r.get("receivable_amount"))));
            m.put("order_count", ((Number) r.get("order_count")).longValue());
            res.add(m);
        }
        return res;
    }

    /** 供应商对账 */
    public List<Map<String, Object>> supplierReconciliation(int limit) {
        limit = Math.max(1, Math.min(limit, 100));
        List<Map<String, Object>> rows = statsMapper.supplierReconciliation(limit);
        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("supplier_id", ((Number) r.get("supplier_id")).longValue());
            m.put("supplier_name", r.get("supplier_name"));
            m.put("total_purchase", round2(toDouble(r.get("total_purchase"))));
            m.put("paid_amount", round2(toDouble(r.get("paid_amount"))));
            m.put("payable_amount", round2(toDouble(r.get("payable_amount"))));
            m.put("order_count", ((Number) r.get("order_count")).longValue());
            res.add(m);
        }
        return res;
    }

    // 供 AgentService 复用的工具数据方法
    public List<Map<String, Object>> agentSalesRankData() {
        List<Map<String, Object>> rows = statsMapper.agentSalesRank();
        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("product_name", r.get("product_name"));
            m.put("total_quantity", ((Number) r.get("total_quantity")).longValue());
            m.put("total_amount", round2(toDouble(r.get("total_amount"))));
            res.add(m);
        }
        return res;
    }

    public Map<String, Object> agentSalesSummaryData() {
        LocalDateTime start = LocalDateTime.now().minusDays(30);
        Map<String, Object> row = statsMapper.agentSalesSummary(start);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sales_amount", round2(toDouble(row.get("sales_amount"))));
        m.put("order_count", ((Number) row.get("order_count")).longValue());
        m.put("scope", "近30天，按订单更新时间统计已发货及已完成订单");
        return m;
    }

    public double agentInventoryValue() { return round2(nullTo0(statsMapper.agentInventoryValue())); }

    // ---------- 工具方法 ----------
    private static class DateRange { final LocalDateTime start, end; DateRange(LocalDateTime s, LocalDateTime e) { start = s; end = e; } }

    private DateRange dateRange(String startStr, String endStr, int defaultDays) {
        LocalDate endLD = parseDate(endStr) != null ? parseDate(endStr) : LocalDate.now();
        LocalDate startLD = parseDate(startStr) != null ? parseDate(startStr) : endLD.minusDays(defaultDays - 1);
        return new DateRange(startLD.atStartOfDay(), endLD.plusDays(1).atStartOfDay());
    }

    private LocalDate parseDate(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        try { return LocalDate.parse(s.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd")); }
        catch (Exception e) { return null; }
    }

    private YearMonth parseYM(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        try { return YearMonth.parse(s.trim(), DateTimeFormatter.ofPattern("yyyy-MM")); }
        catch (Exception e) { return null; }
    }

    private static String fmtMin(LocalDateTime t) { return t.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")); }
    private static double toDouble(Object o) { return o == null ? 0 : ((Number) o).doubleValue(); }
    private static double nullTo0(Double d) { return d == null ? 0 : d; }
    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
    private static double profitRate(double profit, double amount) { return amount == 0 ? 0 : Math.round(profit / amount * 10000.0) / 100.0; }
}
