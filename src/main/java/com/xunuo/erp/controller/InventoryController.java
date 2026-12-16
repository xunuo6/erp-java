package com.xunuo.erp.controller;

import com.xunuo.erp.common.PageUtil;
import com.xunuo.erp.entity.InventoryLog;
import com.xunuo.erp.entity.Product;
import com.xunuo.erp.mapper.InventoryLogMapper;
import com.xunuo.erp.mapper.InventoryMapper;
import com.xunuo.erp.mapper.ProductMapper;
import com.xunuo.erp.service.InventoryService;
import com.xunuo.erp.util.DtoUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 库存管理接口：库存列表、退货可用库存、预警、日志、盘点调整 */
@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;
    private final ProductMapper productMapper;
    private final InventoryMapper inventoryMapper;
    private final InventoryLogMapper logMapper;

    @GetMapping
    public Map<String, Object> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int per_page,
            @RequestParam(required = false, defaultValue = "") String search) {
        LambdaQueryWrapper<Product> q = new LambdaQueryWrapper<>();
        if (search != null && !search.isEmpty()) {
            q.and(w -> w.like(Product::getCode, search).or().like(Product::getName, search)
                    .or().like(Product::getManufacturer, search));
        }
        q.orderByAsc(Product::getCode);
        Page<Product> p = productMapper.selectPage(new Page<>(page, per_page), q);
        List<Map<String, Object>> data = new ArrayList<>();
        for (Product prod : p.getRecords()) {
            com.xunuo.erp.entity.Inventory inv = inventoryMapper.selectOne(
                    new LambdaQueryWrapper<com.xunuo.erp.entity.Inventory>()
                            .eq(com.xunuo.erp.entity.Inventory::getProductId, prod.getId()));
            data.add(DtoUtil.product(prod, inv));
        }
        return PageUtil.page(data, p.getTotal(), page, per_page);
    }

    @GetMapping("/returnable")
    public List<Map<String, Object>> returnable() {
        return inventoryService.returnable();
    }

    @GetMapping("/alerts")
    public Map<String, Object> alerts() {
        List<Map<String, Object>> alerts = inventoryService.getStockAlerts();
        Map<String, Object> res = new java.util.LinkedHashMap<>();
        res.put("count", alerts.size());
        res.put("alerts", alerts);
        return res;
    }

    @GetMapping("/logs")
    public Map<String, Object> logs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int per_page,
            @RequestParam(required = false) Long product_id) {
        LambdaQueryWrapper<InventoryLog> q = new LambdaQueryWrapper<>();
        if (product_id != null) q.eq(InventoryLog::getProductId, product_id);
        q.orderByDesc(InventoryLog::getCreatedAt);
        Page<InventoryLog> p = logMapper.selectPage(new Page<>(page, per_page), q);
        List<Map<String, Object>> data = new ArrayList<>();
        for (InventoryLog log : p.getRecords()) {
            Product prod = productMapper.selectById(log.getProductId());
            log.setProductName(prod == null ? "" : prod.getName());
            data.add(DtoUtil.inventoryLog(log));
        }
        return PageUtil.page(data, p.getTotal(), page, per_page);
    }

    @PostMapping("/adjust")
    public Map<String, Object> adjust(@RequestBody Map<String, Object> body) {
        Long productId = body.get("product_id") == null ? null : Long.valueOf(String.valueOf(body.get("product_id")));
        int qty = body.get("quantity") == null ? 0 : Integer.parseInt(String.valueOf(body.get("quantity")));
        String remark = body.get("remark") == null ? "" : String.valueOf(body.get("remark"));
        if (productId == null) throw com.xunuo.erp.common.ApiException.badRequest("商品ID无效");
        inventoryService.adjust(productId, qty, remark);
        return PageUtil.ok("调整成功");
    }
}
