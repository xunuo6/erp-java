package com.xunuo.erp.controller;

import com.xunuo.erp.service.ProductService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/** 商品管理接口：CRUD、批量删除、导入、模板下载 */
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public Map<String, Object> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int per_page) {
        return productService.list(page, per_page);
    }

    @PostMapping
    public Map<String, Object> create(@RequestBody Map<String, Object> body) {
        return productService.create(body);
    }

    @PutMapping("/{pid}")
    public Map<String, Object> update(@PathVariable Long pid, @RequestBody Map<String, Object> body) {
        return productService.update(pid, body);
    }

    @DeleteMapping("/{pid}")
    public Map<String, Object> delete(@PathVariable Long pid) {
        return productService.delete(pid);
    }

    @PostMapping("/batch-delete")
    public Map<String, Object> batchDelete(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Long> ids = (List<Long>) body.get("ids");
        return productService.batchDelete(ids);
    }

    @PostMapping("/import")
    public Map<String, Object> importProducts(@RequestParam("file") MultipartFile file) {
        return productService.importProducts(file);
    }

    @GetMapping("/template")
    public ResponseEntity<byte[]> template(HttpServletResponse response) throws IOException {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=product_template.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=utf-8"))
                .body(productService.templateBytes());
    }
}
