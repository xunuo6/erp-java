package com.xunuo.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xunuo.erp.common.ApiException;
import com.xunuo.erp.common.PageUtil;
import com.xunuo.erp.entity.*;
import com.xunuo.erp.mapper.*;
import com.xunuo.erp.util.DtoUtil;
import com.xunuo.erp.util.OrderNoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 商品报损 / 报溢服务 */
@Service
@RequiredArgsConstructor
public class DamageOverflowService {

    private final DamageReportMapper damageMapper;
    private final OverflowReportMapper overflowMapper;
    private final ProductMapper productMapper;
    private final com.xunuo.erp.mapper.InventoryMapper inventoryMapper;
    private final InventoryService inventoryService;

    // ==================== 报损 ====================
    public Map<String, Object> listDamage(int page, int perPage, String status) {
        LambdaQueryWrapper<DamageReport> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isEmpty()) q.eq(DamageReport::getStatus, status);
        q.orderByDesc(DamageReport::getCreatedAt);
        Page<DamageReport> p = damageMapper.selectPage(new Page<>(page, perPage), q);
        List<Map<String, Object>> data = new ArrayList<>();
        for (DamageReport r : p.getRecords()) data.add(damageMap(r));
        return PageUtil.page(data, p.getTotal(), page, perPage);
    }

    private Map<String, Object> damageMap(DamageReport r) {
        Product p = productMapper.selectById(r.getProductId());
        r.setProductName(p == null ? "" : p.getName());
        r.setProductCode(p == null ? "" : p.getCode());
        return DtoUtil.damage(r);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createDamage(Map<String, Object> d) {
        Object pidObj = d.get("product_id");
        if (pidObj == null || String.valueOf(pidObj).isEmpty()) throw ApiException.badRequest("请选择商品");
        Long pid = Long.valueOf(String.valueOf(pidObj));
        int quantity = parseInt(d.get("quantity"), 0);
        String reason = str(d.get("reason"));
        if (quantity <= 0) throw ApiException.badRequest("报损数量必须大于0");
        if (reason.isEmpty()) throw ApiException.badRequest("请选择报损原因");
        Product product = productMapper.selectById(pid);
        if (product == null) throw ApiException.notFound("商品不存在");
        Inventory inv = inventoryMapper.selectOne(new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, pid));
        int stock = inv == null ? 0 : (inv.getQuantity() == null ? 0 : inv.getQuantity());
        if (quantity > stock) throw ApiException.badRequest("报损数量(" + quantity + ")不能大于当前库存(" + stock + ")");

        DamageReport r = new DamageReport();
        r.setReportNo(OrderNoUtil.generate("DM"));
        r.setProductId(pid);
        r.setQuantity(quantity);
        r.setReason(reason);
        r.setRemark(str(d.get("remark")));
        r.setStatus("draft");
        r.setLossAmount(Math.round(quantity * nullTo0(product.getPurchasePrice()) * 100) / 100.0);
        damageMapper.insert(r);
        return damageMap(r);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> damageTransition(Long rid, String action) {
        DamageReport r = damageMapper.selectById(rid);
        if (r == null) throw ApiException.notFound("报损单不存在");
        String cur = r.getStatus();
        switch (action) {
            case "submit":
                if (!"draft".equals(cur)) throw ApiException.badRequest("只有草稿状态才能提交");
                r.setStatus("submitted"); break;
            case "approve":
                if (!"submitted".equals(cur)) throw ApiException.badRequest("只有已提交的报损单才能审核");
                r.setStatus("approved"); break;
            case "execute":
                if (!"approved".equals(cur)) throw ApiException.badRequest("只有已审核的报损单才能执行");
                inventoryService.updateInventory(r.getProductId(), -r.getQuantity(), "damage_out",
                        r.getReportNo(), "商品报损: " + r.getReason());
                r.setStatus("executed"); break;
            case "cancel":
                if ("executed".equals(cur) || "cancelled".equals(cur)) throw ApiException.badRequest("已执行/已取消的报损单无法取消");
                r.setStatus("cancelled"); break;
            default: throw ApiException.badRequest("未知操作");
        }
        damageMapper.updateById(r);
        return damageMap(r);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchDeleteDamage(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw ApiException.badRequest("请提供要删除的ID");
        int deleted = 0;
        for (Long rid : ids) {
            DamageReport r = damageMapper.selectById(rid);
            if (r != null && ("draft".equals(r.getStatus()) || "cancelled".equals(r.getStatus()))) {
                damageMapper.deleteById(rid);
                deleted++;
            }
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "成功删除" + deleted + "个报损单");
        res.put("deleted", deleted);
        return res;
    }

    // ==================== 报溢 ====================
    public Map<String, Object> listOverflow(int page, int perPage, String status) {
        LambdaQueryWrapper<OverflowReport> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isEmpty()) q.eq(OverflowReport::getStatus, status);
        q.orderByDesc(OverflowReport::getCreatedAt);
        Page<OverflowReport> p = overflowMapper.selectPage(new Page<>(page, perPage), q);
        List<Map<String, Object>> data = new ArrayList<>();
        for (OverflowReport r : p.getRecords()) data.add(overflowMap(r));
        return PageUtil.page(data, p.getTotal(), page, perPage);
    }

    private Map<String, Object> overflowMap(OverflowReport r) {
        Product p = productMapper.selectById(r.getProductId());
        r.setProductName(p == null ? "" : p.getName());
        r.setProductCode(p == null ? "" : p.getCode());
        return DtoUtil.overflow(r);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOverflow(Map<String, Object> d) {
        Object pidObj = d.get("product_id");
        if (pidObj == null || String.valueOf(pidObj).isEmpty()) throw ApiException.badRequest("请选择商品");
        Long pid = Long.valueOf(String.valueOf(pidObj));
        int quantity = parseInt(d.get("quantity"), 0);
        String reason = str(d.get("reason"));
        if (quantity <= 0) throw ApiException.badRequest("报溢数量必须大于0");
        if (reason.isEmpty()) throw ApiException.badRequest("请选择报溢原因");
        Product product = productMapper.selectById(pid);
        if (product == null) throw ApiException.notFound("商品不存在");

        OverflowReport r = new OverflowReport();
        r.setReportNo(OrderNoUtil.generate("OV"));
        r.setProductId(pid);
        r.setQuantity(quantity);
        r.setReason(reason);
        r.setRemark(str(d.get("remark")));
        r.setStatus("draft");
        r.setAmount(Math.round(quantity * nullTo0(product.getPurchasePrice()) * 100) / 100.0);
        overflowMapper.insert(r);
        return overflowMap(r);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> overflowTransition(Long rid, String action) {
        OverflowReport r = overflowMapper.selectById(rid);
        if (r == null) throw ApiException.notFound("报溢单不存在");
        String cur = r.getStatus();
        switch (action) {
            case "submit":
                if (!"draft".equals(cur)) throw ApiException.badRequest("只有草稿状态才能提交");
                r.setStatus("submitted"); break;
            case "approve":
                if (!"submitted".equals(cur)) throw ApiException.badRequest("只有已提交的报溢单才能审核");
                r.setStatus("approved"); break;
            case "execute":
                if (!"approved".equals(cur)) throw ApiException.badRequest("只有已审核的报溢单才能执行");
                // 与 Python 版等价：报溢执行为 -quantity（保留现有行为）
                inventoryService.updateInventory(r.getProductId(), -r.getQuantity(), "overflow_out",
                        r.getReportNo(), "商品报溢: " + r.getReason());
                r.setStatus("executed"); break;
            case "cancel":
                if ("executed".equals(cur) || "cancelled".equals(cur)) throw ApiException.badRequest("已执行/已取消的报溢单无法取消");
                r.setStatus("cancelled"); break;
            default: throw ApiException.badRequest("未知操作");
        }
        overflowMapper.updateById(r);
        return overflowMap(r);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchDeleteOverflow(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw ApiException.badRequest("请提供要删除的ID");
        int deleted = 0;
        for (Long rid : ids) {
            OverflowReport r = overflowMapper.selectById(rid);
            if (r != null && ("draft".equals(r.getStatus()) || "cancelled".equals(r.getStatus()))) {
                overflowMapper.deleteById(rid);
                deleted++;
            }
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "成功删除" + deleted + "个报溢单");
        res.put("deleted", deleted);
        return res;
    }

    private static int parseInt(Object o, int def) { try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; } }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
    private static double nullTo0(Double d) { return d == null ? 0 : d; }
}
