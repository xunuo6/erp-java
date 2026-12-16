package com.xunuo.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xunuo.erp.common.ApiException;
import com.xunuo.erp.common.PageUtil;
import com.xunuo.erp.entity.*;
import com.xunuo.erp.mapper.*;
import com.xunuo.erp.util.DtoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 供应商 & 客户管理服务 */
@Service
@RequiredArgsConstructor
public class PartnerService {

    private final SupplierMapper supplierMapper;
    private final CustomerMapper customerMapper;
    private final PurchaseOrderMapper purchaseOrderMapper;
    private final PurchaseOrderItemMapper purchaseItemMapper;
    private final SalesOrderMapper salesOrderMapper;
    private final SalesOrderItemMapper salesItemMapper;

    // ==================== 供应商 ====================
    public Map<String, Object> listSuppliers(int page, int perPage) {
        Page<Supplier> p = supplierMapper.selectPage(new Page<>(page, perPage),
                new LambdaQueryWrapper<Supplier>().orderByDesc(Supplier::getId));
        List<Map<String, Object>> data = new ArrayList<>();
        for (Supplier s : p.getRecords()) data.add(DtoUtil.supplier(s));
        return PageUtil.page(data, p.getTotal(), page, perPage);
    }

    public Map<String, Object> createSupplier(Map<String, Object> d) {
        Supplier s = new Supplier();
        s.setName(str(d.get("name")));
        s.setContactPerson(str(d.get("contact_person")));
        s.setPhone(str(d.get("phone")));
        s.setEmail(str(d.get("email")));
        s.setAddress(str(d.get("address")));
        s.setRating(d.get("rating") == null ? 3 : Integer.parseInt(String.valueOf(d.get("rating"))));
        s.setCooperationHistory(str(d.get("cooperation_history")));
        supplierMapper.insert(s);
        return DtoUtil.supplier(s);
    }

    public Map<String, Object> updateSupplier(Long sid, Map<String, Object> d) {
        Supplier s = supplierMapper.selectById(sid);
        if (s == null) throw ApiException.notFound("供应商不存在");
        if (d.containsKey("name")) s.setName(str(d.get("name")));
        if (d.containsKey("contact_person")) s.setContactPerson(str(d.get("contact_person")));
        if (d.containsKey("phone")) s.setPhone(str(d.get("phone")));
        if (d.containsKey("email")) s.setEmail(str(d.get("email")));
        if (d.containsKey("address")) s.setAddress(str(d.get("address")));
        if (d.containsKey("rating")) s.setRating(Integer.parseInt(String.valueOf(d.get("rating"))));
        if (d.containsKey("cooperation_history")) s.setCooperationHistory(str(d.get("cooperation_history")));
        supplierMapper.updateById(s);
        return DtoUtil.supplier(s);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteSupplier(Long sid) {
        Supplier s = supplierMapper.selectById(sid);
        if (s == null) throw ApiException.notFound("供应商不存在");
        List<PurchaseOrder> orders = purchaseOrderMapper.selectList(
                new LambdaQueryWrapper<PurchaseOrder>().eq(PurchaseOrder::getSupplierId, sid));
        for (PurchaseOrder o : orders) {
            purchaseItemMapper.delete(new LambdaQueryWrapper<PurchaseOrderItem>().eq(PurchaseOrderItem::getOrderId, o.getId()));
            purchaseOrderMapper.deleteById(o.getId());
        }
        supplierMapper.deleteById(sid);
        return PageUtil.ok("删除成功");
    }

    // ==================== 客户 ====================
    public Map<String, Object> listCustomers(int page, int perPage) {
        Page<Customer> p = customerMapper.selectPage(new Page<>(page, perPage),
                new LambdaQueryWrapper<Customer>().orderByDesc(Customer::getId));
        List<Map<String, Object>> data = new ArrayList<>();
        for (Customer c : p.getRecords()) data.add(DtoUtil.customer(c));
        return PageUtil.page(data, p.getTotal(), page, perPage);
    }

    public Map<String, Object> createCustomer(Map<String, Object> d) {
        Customer c = new Customer();
        c.setName(str(d.get("name")));
        c.setContactPerson(str(d.get("contact_person")));
        c.setPhone(str(d.get("phone")));
        c.setEmail(str(d.get("email")));
        c.setAddress(str(d.get("address")));
        c.setRegion(str(d.get("region")));
        customerMapper.insert(c);
        return DtoUtil.customer(c);
    }

    public Map<String, Object> updateCustomer(Long cid, Map<String, Object> d) {
        Customer c = customerMapper.selectById(cid);
        if (c == null) throw ApiException.notFound("客户不存在");
        if (d.containsKey("name")) c.setName(str(d.get("name")));
        if (d.containsKey("contact_person")) c.setContactPerson(str(d.get("contact_person")));
        if (d.containsKey("phone")) c.setPhone(str(d.get("phone")));
        if (d.containsKey("email")) c.setEmail(str(d.get("email")));
        if (d.containsKey("address")) c.setAddress(str(d.get("address")));
        if (d.containsKey("region")) c.setRegion(str(d.get("region")));
        customerMapper.updateById(c);
        return DtoUtil.customer(c);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteCustomer(Long cid) {
        Customer c = customerMapper.selectById(cid);
        if (c == null) throw ApiException.notFound("客户不存在");
        List<SalesOrder> orders = salesOrderMapper.selectList(
                new LambdaQueryWrapper<SalesOrder>().eq(SalesOrder::getCustomerId, cid));
        for (SalesOrder o : orders) {
            salesItemMapper.delete(new LambdaQueryWrapper<SalesOrderItem>().eq(SalesOrderItem::getOrderId, o.getId()));
            salesOrderMapper.deleteById(o.getId());
        }
        customerMapper.deleteById(cid);
        return PageUtil.ok("删除成功");
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}
