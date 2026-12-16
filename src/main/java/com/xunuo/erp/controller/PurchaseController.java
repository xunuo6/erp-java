package com.xunuo.erp.controller;

import com.xunuo.erp.service.PurchaseService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 采购进货接口 */
@RestController
@RequestMapping("/api/purchase-orders")
@RequiredArgsConstructor
public class PurchaseController {

    private final PurchaseService purchaseService;

    @GetMapping
    public Map<String, Object> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int per_page,
            @RequestParam(required = false, defaultValue = "") String status) {
        return purchaseService.list(page, per_page, status);
    }

    @PostMapping
    public Map<String, Object> create(@RequestBody Map<String, Object> body) {
        return purchaseService.create(body);
    }

    @PostMapping("/{oid}/receive")
    public Map<String, Object> receive(@PathVariable Long oid) {
        return purchaseService.receive(oid);
    }

    @PostMapping("/{oid}/approve")
    public Map<String, Object> approve(@PathVariable Long oid) {
        return purchaseService.approve(oid);
    }

    @PostMapping("/{oid}/pay")
    public Map<String, Object> pay(@PathVariable Long oid) {
        return purchaseService.pay(oid);
    }

    @PostMapping("/batch-delete")
    public Map<String, Object> batchDelete(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Long> ids = (List<Long>) body.get("ids");
        return purchaseService.batchDelete(ids);
    }
}
