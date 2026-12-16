package com.xunuo.erp.controller;

import com.xunuo.erp.service.SalesService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 销售出货接口 */
@RestController
@RequestMapping("/api/sales-orders")
@RequiredArgsConstructor
public class SalesController {

    private final SalesService salesService;

    @GetMapping
    public Map<String, Object> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int per_page,
            @RequestParam(required = false, defaultValue = "") String status) {
        return salesService.list(page, per_page, status);
    }

    @PostMapping
    public Map<String, Object> create(@RequestBody Map<String, Object> body) {
        return salesService.create(body);
    }

    @PostMapping("/{oid}/confirm")
    public Map<String, Object> confirm(@PathVariable Long oid) {
        return salesService.confirm(oid);
    }

    @PostMapping("/{oid}/collect")
    public Map<String, Object> collect(@PathVariable Long oid) {
        return salesService.collect(oid);
    }

    @PostMapping("/{oid}/ship")
    public Map<String, Object> ship(@PathVariable Long oid) {
        return salesService.ship(oid);
    }

    @PostMapping("/{oid}/complete")
    public Map<String, Object> complete(@PathVariable Long oid) {
        return salesService.complete(oid);
    }

    @PostMapping("/batch-delete")
    public Map<String, Object> batchDelete(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Long> ids = (List<Long>) body.get("ids");
        return salesService.batchDelete(ids);
    }
}
