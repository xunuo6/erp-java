package com.xunuo.erp.controller;

import com.xunuo.erp.service.ReturnService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 供应商退货接口 */
@RestController
@RequestMapping("/api/return-orders")
@RequiredArgsConstructor
public class ReturnController {

    private final ReturnService returnService;

    @GetMapping
    public Map<String, Object> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int per_page,
            @RequestParam(required = false, defaultValue = "") String status) {
        return returnService.list(page, per_page, status);
    }

    @PostMapping
    public Map<String, Object> create(@RequestBody Map<String, Object> body) {
        return returnService.create(body);
    }

    @PostMapping("/{oid}/submit")
    public Map<String, Object> submit(@PathVariable Long oid) { return returnService.transition(oid, "submit"); }

    @PostMapping("/{oid}/approve")
    public Map<String, Object> approve(@PathVariable Long oid) { return returnService.transition(oid, "approve"); }

    @PostMapping("/{oid}/return")
    public Map<String, Object> doReturn(@PathVariable Long oid) { return returnService.transition(oid, "return"); }

    @PostMapping("/{oid}/refund")
    public Map<String, Object> refund(@PathVariable Long oid) { return returnService.transition(oid, "refund"); }

    @PostMapping("/{oid}/complete")
    public Map<String, Object> complete(@PathVariable Long oid) { return returnService.transition(oid, "complete"); }

    @PostMapping("/{oid}/cancel")
    public Map<String, Object> cancel(@PathVariable Long oid) { return returnService.transition(oid, "cancel"); }

    @PostMapping("/batch-delete")
    public Map<String, Object> batchDelete(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Long> ids = (List<Long>) body.get("ids");
        return returnService.batchDelete(ids);
    }
}
