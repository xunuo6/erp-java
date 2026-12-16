package com.xunuo.erp.controller;

import com.xunuo.erp.service.PartnerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 供应商 & 客户管理接口 */
@RestController
@RequiredArgsConstructor
public class PartnerController {

    private final PartnerService partnerService;

    // 供应商
    @GetMapping("/api/suppliers")
    public Map<String, Object> listSuppliers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int per_page) {
        return partnerService.listSuppliers(page, per_page);
    }

    @PostMapping("/api/suppliers")
    public Map<String, Object> createSupplier(@RequestBody Map<String, Object> body) {
        return partnerService.createSupplier(body);
    }

    @PutMapping("/api/suppliers/{sid}")
    public Map<String, Object> updateSupplier(@PathVariable Long sid, @RequestBody Map<String, Object> body) {
        return partnerService.updateSupplier(sid, body);
    }

    @DeleteMapping("/api/suppliers/{sid}")
    public Map<String, Object> deleteSupplier(@PathVariable Long sid) {
        return partnerService.deleteSupplier(sid);
    }

    // 客户
    @GetMapping("/api/customers")
    public Map<String, Object> listCustomers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int per_page) {
        return partnerService.listCustomers(page, per_page);
    }

    @PostMapping("/api/customers")
    public Map<String, Object> createCustomer(@RequestBody Map<String, Object> body) {
        return partnerService.createCustomer(body);
    }

    @PutMapping("/api/customers/{cid}")
    public Map<String, Object> updateCustomer(@PathVariable Long cid, @RequestBody Map<String, Object> body) {
        return partnerService.updateCustomer(cid, body);
    }

    @DeleteMapping("/api/customers/{cid}")
    public Map<String, Object> deleteCustomer(@PathVariable Long cid) {
        return partnerService.deleteCustomer(cid);
    }
}
