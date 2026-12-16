package com.xunuo.erp.controller;

import com.xunuo.erp.service.DamageOverflowService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 商品报溢接口 */
@RestController
@RequestMapping("/api/overflow-reports")
@RequiredArgsConstructor
public class OverflowController {

    private final DamageOverflowService service;

    @GetMapping
    public Map<String, Object> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int per_page,
            @RequestParam(required = false, defaultValue = "") String status) {
        return service.listOverflow(page, per_page, status);
    }

    @PostMapping
    public Map<String, Object> create(@RequestBody Map<String, Object> body) {
        return service.createOverflow(body);
    }

    @PostMapping("/{rid}/submit")
    public Map<String, Object> submit(@PathVariable Long rid) { return service.overflowTransition(rid, "submit"); }

    @PostMapping("/{rid}/approve")
    public Map<String, Object> approve(@PathVariable Long rid) { return service.overflowTransition(rid, "approve"); }

    @PostMapping("/{rid}/execute")
    public Map<String, Object> execute(@PathVariable Long rid) { return service.overflowTransition(rid, "execute"); }

    @PostMapping("/{rid}/cancel")
    public Map<String, Object> cancel(@PathVariable Long rid) { return service.overflowTransition(rid, "cancel"); }

    @PostMapping("/batch-delete")
    public Map<String, Object> batchDelete(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Long> ids = (List<Long>) body.get("ids");
        return service.batchDeleteOverflow(ids);
    }
}
