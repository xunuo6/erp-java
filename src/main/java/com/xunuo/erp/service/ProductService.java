package com.xunuo.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xunuo.erp.common.ApiException;
import com.xunuo.erp.common.PageUtil;
import com.xunuo.erp.entity.*;
import com.xunuo.erp.mapper.*;
import com.xunuo.erp.util.DtoUtil;
import com.xunuo.erp.util.OrderNoUtil;
import com.xunuo.erp.util.XlsxParser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** 商品管理服务：CRUD、批量删除、CSV/Excel 导入 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductMapper productMapper;
    private final InventoryMapper inventoryMapper;
    private final InventoryLogMapper logMapper;
    private final SupplierMapper supplierMapper;
    private final PurchaseOrderMapper purchaseOrderMapper;
    private final PurchaseOrderItemMapper purchaseItemMapper;

    public Map<String, Object> list(int page, int perPage) {
        Page<Product> p = productMapper.selectPage(new Page<>(page, perPage),
                new LambdaQueryWrapper<Product>().orderByDesc(Product::getId));
        List<Map<String, Object>> data = new ArrayList<>();
        for (Product prod : p.getRecords()) {
            Inventory inv = inventoryMapper.selectOne(new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, prod.getId()));
            data.add(DtoUtil.product(prod, inv));
        }
        return PageUtil.page(data, p.getTotal(), page, perPage);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(Map<String, Object> d) {
        String name = str(d.get("name"));
        if (name.isEmpty()) throw ApiException.badRequest("商品名称不能为空");
        String code = str(d.get("code"));
        if (productMapper.selectOne(new LambdaQueryWrapper<Product>().eq(Product::getCode, code)) != null) {
            throw ApiException.badRequest("商品编码 \"" + code + "\" 已存在，请更换编码");
        }
        Product p = new Product();
        p.setCode(code);
        p.setName(name);
        p.setCategory(str(d.get("category")));
        p.setModel(str(d.get("model")));
        p.setManufacturer(str(d.get("manufacturer")));
        p.setUnit(d.get("unit") == null ? "个" : str(d.get("unit")));
        p.setPurchasePrice(num(d.get("purchase_price"), 0));
        p.setSalePrice(num(d.get("sale_price"), 0));
        p.setSafetyStock(inum(d.get("safety_stock"), 10));
        productMapper.insert(p);

        int initial = inum(d.get("initial_stock"), 0);
        Inventory inv = new Inventory();
        inv.setProductId(p.getId());
        inv.setQuantity(initial);
        inventoryMapper.insert(inv);

        InventoryLog log = new InventoryLog();
        log.setProductId(p.getId());
        log.setChangeType("create");
        log.setChangeQuantity(initial);
        log.setBeforeQuantity(0);
        log.setAfterQuantity(initial);
        log.setReferenceNo("NEW-" + code);
        log.setRemark("新建商品" + (initial > 0 ? "，初始库存 " + initial : "，库存为0"));
        logMapper.insert(log);

        return DtoUtil.product(p, inv);
    }

    public Map<String, Object> update(Long pid, Map<String, Object> d) {
        Product p = productMapper.selectById(pid);
        if (p == null) throw ApiException.notFound("商品不存在");
        if (d.containsKey("name")) p.setName(str(d.get("name")));
        if (d.containsKey("code")) p.setCode(str(d.get("code")));
        if (d.containsKey("category")) p.setCategory(str(d.get("category")));
        if (d.containsKey("model")) p.setModel(str(d.get("model")));
        if (d.containsKey("manufacturer")) p.setManufacturer(str(d.get("manufacturer")));
        if (d.containsKey("unit")) p.setUnit(str(d.get("unit")));
        if (d.containsKey("purchase_price")) p.setPurchasePrice(num(d.get("purchase_price"), 0));
        if (d.containsKey("sale_price")) p.setSalePrice(num(d.get("sale_price"), 0));
        if (d.containsKey("safety_stock")) p.setSafetyStock(inum(d.get("safety_stock"), 10));
        productMapper.updateById(p);
        Inventory inv = inventoryMapper.selectOne(new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, pid));
        return DtoUtil.product(p, inv);
    }

    private void deleteOne(Long pid) {
        Product p = productMapper.selectById(pid);
        if (p == null) return;
        inventoryMapper.delete(new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, pid));
        logMapper.delete(new LambdaQueryWrapper<InventoryLog>().eq(InventoryLog::getProductId, pid));
        productMapper.deleteById(pid);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> delete(Long pid) {
        if (productMapper.selectById(pid) == null) throw ApiException.notFound("商品不存在");
        deleteOne(pid);
        return PageUtil.ok("删除成功");
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchDelete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw ApiException.badRequest("请提供要删除的商品ID列表");
        for (Long pid : ids) deleteOne(pid);
        return PageUtil.ok("成功删除 " + ids.size() + " 个商品");
    }

    /** 导入模板 CSV 内容 */
    public byte[] templateBytes() {
        String csv = "商品编码,商品名称,类别,型号,供应商,单位,采购价,销售价,安全库存,库存数量\n"
                + "LX-20-S,20寸登机箱-银色,行李箱,LX-20,新秀丽,个,180,359,50,50\n"
                + "LX-24-S,24寸托运箱-银色,行李箱,LX-24,新秀丽,个,260,499,40,40\n"
                + "LX-28-T,28寸托运箱-钛金灰,行李箱,LX-28,外交官,个,320,659,30,30\n";
        byte[] body = csv.getBytes(StandardCharsets.UTF_8);
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] out = new byte[bom.length + body.length];
        System.arraycopy(bom, 0, out, 0, bom.length);
        System.arraycopy(body, 0, out, bom.length, body.length);
        return out;
    }

    /** 批量导入：CSV / XLSX，按供应商分组生成草稿采购订单 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> importProducts(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getOriginalFilename() == null) {
            throw ApiException.badRequest("未选择文件");
        }
        String filename = file.getOriginalFilename().toLowerCase();
        List<Map<String, String>> rows;
        try {
            byte[] content = file.getBytes();
            if (filename.endsWith(".csv")) rows = parseCsv(content);
            else if (filename.endsWith(".xlsx") || filename.endsWith(".xls")) rows = parseXlsx(content);
            else throw ApiException.badRequest("不支持的文件格式，请上传 .csv 或 .xlsx 文件");
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.badRequest("文件解析失败: " + e.getMessage());
        }

        int created = 0, updated = 0, skipped = 0;
        List<String> errors = new ArrayList<>();
        List<Map<String, Object>> createdProducts = new ArrayList<>();
        List<ImportItem> processed = new ArrayList<>();

        for (int i = 0; i < rows.size(); i++) {
            Map<String, String> row = rows.get(i);
            int line = i + 2;
            String code = pick(row, "code", "商品编码");
            String name = pick(row, "name", "商品名称");
            if (code.isEmpty() || name.isEmpty()) {
                errors.add("第" + line + "行: 商品编码或名称为空，跳过");
                skipped++;
                continue;
            }
            int qty = parseQty(pick(row, "quantity", "库存数量"));
            double price = parsePrice(pick(row, "purchase_price", "采购价"));
            String supplierName = pick(row, "supplier", "供应商", "manufacturer", "生产厂商");

            Product existing = productMapper.selectOne(new LambdaQueryWrapper<Product>().eq(Product::getCode, code));
            if (existing != null) {
                if (qty == 0) {
                    errors.add("第" + line + "行(" + name + "): 编码 " + code + " 已存在，但数量为0，未产生采购记录");
                    skipped++;
                    continue;
                }
                if (supplierName.isEmpty()) supplierName = nvl(existing.getManufacturer());
                double up = price != 0 ? price : nullTo0(existing.getPurchasePrice());
                processed.add(new ImportItem(existing, qty, up, supplierName));
                errors.add("第" + line + "行(" + name + "): 编码 " + code + " 已存在，库存 +" + qty + "，已纳入采购订单");
                updated++;
                continue;
            }
            try {
                Product p = new Product();
                p.setCode(code);
                p.setName(name);
                p.setCategory(pick(row, "category", "分类"));
                p.setModel(pick(row, "model", "型号"));
                p.setManufacturer(supplierName);
                p.setUnit(pickDefault(row, "个", "unit", "单位"));
                p.setPurchasePrice(price);
                p.setSalePrice(parsePrice(pick(row, "sale_price", "销售价")));
                p.setSafetyStock(parseQty(pickDefault(row, "10", "safety_stock", "安全库存")));
                productMapper.insert(p);
                createdProducts.add(DtoUtil.product(p, null));
                created++;
                processed.add(new ImportItem(p, qty, price, supplierName));
            } catch (Exception e) {
                errors.add("第" + line + "行(" + name + "): 数据格式错误 - " + e.getMessage());
                skipped++;
            }
        }

        // 按供应商分组生成采购订单
        Map<String, List<ImportItem>> groups = new LinkedHashMap<>();
        for (ImportItem it : processed) groups.computeIfAbsent(it.supplierName, k -> new ArrayList<>()).add(it);
        Supplier defaultSupplier = supplierMapper.selectOne(new LambdaQueryWrapper<Supplier>().last("LIMIT 1"));
        int poCount = 0;
        for (Map.Entry<String, List<ImportItem>> entry : groups.entrySet()) {
            String sName = entry.getKey();
            Supplier supplier = supplierMapper.selectOne(new LambdaQueryWrapper<Supplier>().eq(Supplier::getName, sName));
            if (supplier == null && !sName.isEmpty()) {
                supplier = supplierMapper.selectOne(new LambdaQueryWrapper<Supplier>().like(Supplier::getName, sName).last("LIMIT 1"));
            }
            if (supplier == null) supplier = defaultSupplier;
            if (supplier == null) continue;

            double total = 0;
            for (ImportItem it : entry.getValue()) total += it.quantity * it.unitPrice;
            PurchaseOrder order = new PurchaseOrder();
            order.setOrderNo(OrderNoUtil.generate("PO"));
            order.setSupplierId(supplier.getId());
            order.setStatus("draft");
            order.setTotalAmount(Math.round(total * 100) / 100.0);
            order.setRemark("【批量导入】" + (sName.isEmpty() ? "未指定供应商" : sName));
            purchaseOrderMapper.insert(order);
            for (ImportItem it : entry.getValue()) {
                PurchaseOrderItem oi = new PurchaseOrderItem();
                oi.setOrderId(order.getId());
                oi.setProductId(it.product.getId());
                oi.setQuantity(it.quantity);
                oi.setUnitPrice(it.unitPrice);
                oi.setSubtotal(it.quantity * it.unitPrice);
                purchaseItemMapper.insert(oi);
            }
            poCount++;
        }

        String msg = "导入完成：新增 " + created + " 条，更新 " + updated + " 条，跳过 " + skipped + " 条";
        if (poCount > 0) msg += "，生成草稿采购订单 " + poCount + " 张，请前往采购进货页面操作审批→付款→入库";
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", msg);
        res.put("created", created);
        res.put("updated", updated);
        res.put("skipped", skipped);
        res.put("errors", errors.size() > 20 ? errors.subList(0, 20) : errors);
        res.put("products", createdProducts.size() > 50 ? createdProducts.subList(0, 50) : createdProducts);
        res.put("purchase_orders", poCount);
        return res;
    }

    private static class ImportItem {
        final Product product; final int quantity; final double unitPrice; final String supplierName;
        ImportItem(Product product, int quantity, double unitPrice, String supplierName) {
            this.product = product; this.quantity = quantity; this.unitPrice = unitPrice; this.supplierName = supplierName;
        }
    }

    private List<Map<String, String>> parseCsv(byte[] content) {
        List<Map<String, String>> rows = new ArrayList<>();
        String text = decode(content);
        String[] lines = text.split("\\r?\\n");
        if (lines.length == 0) return rows;
        String[] headers = splitCsvLine(stripBom(lines[0]));
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].trim().isEmpty()) continue;
            String[] cells = splitCsvLine(lines[i]);
            Map<String, String> row = new LinkedHashMap<>();
            for (int j = 0; j < headers.length; j++) {
                row.put(headers[j].replace("\uFEFF", "").trim(), j < cells.length ? cells[j] : "");
            }
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, String>> parseXlsx(byte[] content) {
        // 使用 Apache POI？为避免额外依赖，XLSX 通过解压 sharedStrings + sheet XML 简易解析
        // 若项目引入 poi-ooxml 可替换此实现。这里给出基于 SAX 的通用解析。
        return XlsxParser.parse(content);
    }

    private String decode(byte[] content) {
        for (String enc : new String[]{"UTF-8", "GBK", "GB2312"}) {
            try { return new String(content, enc); } catch (Exception ignored) {}
        }
        return new String(content, StandardCharsets.UTF_8);
    }

    private String stripBom(String s) { return s.replace("\uFEFF", ""); }

    private String[] splitCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                else quoted = !quoted;
            } else if (c == ',' && !quoted) { cells.add(cur.toString()); cur.setLength(0); }
            else cur.append(c);
        }
        cells.add(cur.toString());
        return cells.toArray(new String[0]);
    }

    private String pick(Map<String, String> row, String... keys) {
        for (String k : keys) {
            String v = row.get(k);
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return "";
    }

    private String pickDefault(Map<String, String> row, String def, String... keys) {
        String v = pick(row, keys);
        return v.isEmpty() ? def : v;
    }

    private int parseQty(String s) {
        try { return s.isEmpty() ? 0 : (int) Double.parseDouble(s); } catch (Exception e) { return 0; }
    }

    private double parsePrice(String s) {
        try { return s.isEmpty() ? 0 : Double.parseDouble(s); } catch (Exception e) { return 0; }
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
    private static String nvl(String s) { return s == null ? "" : s; }
    private static double num(Object o, double def) {
        if (o == null) return def;
        try { return Double.parseDouble(String.valueOf(o)); } catch (Exception e) { return def; }
    }
    private static int inum(Object o, int def) {
        if (o == null) return def;
        try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; }
    }
    private static double nullTo0(Double d) { return d == null ? 0 : d; }
}
