package com.xunuo.erp.controller;

import com.xunuo.erp.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 仪表盘 + 统计报表 + 对账 接口 */
@RestController
@RequiredArgsConstructor
public class DashboardController {

    private final StatsService statsService;

    @GetMapping("/api/dashboard")
    public Map<String, Object> dashboard() {
        return statsService.dashboard();
    }

    @GetMapping("/api/stats/sales-rank")
    public Object salesRank() {
        return statsService.salesRank();
    }

    @GetMapping("/api/stats/sales-trend")
    public Map<String, Object> salesTrend(
            @RequestParam(defaultValue = "day") String period,
            @RequestParam(required = false) String start_date,
            @RequestParam(required = false) String end_date) {
        return statsService.salesTrend(period, start_date, end_date);
    }

    @GetMapping("/api/stats/profit-products")
    public Object profitProducts(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(required = false) String start_date,
            @RequestParam(required = false) String end_date) {
        return statsService.profitProducts(limit, start_date, end_date);
    }

    @GetMapping("/api/stats/profit-orders")
    public Object profitOrders(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(required = false) String start_date,
            @RequestParam(required = false) String end_date) {
        return statsService.profitOrders(limit, start_date, end_date);
    }

    @GetMapping("/api/reconciliation/customers")
    public Object customerReconciliation(@RequestParam(defaultValue = "10") int limit) {
        return statsService.customerReconciliation(limit);
    }

    @GetMapping("/api/reconciliation/suppliers")
    public Object supplierReconciliation(@RequestParam(defaultValue = "10") int limit) {
        return statsService.supplierReconciliation(limit);
    }
}
