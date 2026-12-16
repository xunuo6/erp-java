package com.xunuo.erp.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.xunuo.erp.entity.*;
import com.xunuo.erp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 演示数据初始化：对应 Python init_demo_data
 * 仅当商品表为空时初始化 3 供应商、3 客户、8 商品及部分初始库存与日志
 */
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final SupplierMapper supplierMapper;
    private final CustomerMapper customerMapper;
    private final ProductMapper productMapper;
    private final InventoryMapper inventoryMapper;
    private final InventoryLogMapper logMapper;

    @Override
    public void run(String... args) {
        if (productMapper.selectCount(null) > 0) return;

        Supplier s1 = supplier("华为技术有限公司", "张经理", "13800001001", "zhang@huawei.com", "深圳市龙岗区", 5, "长期战略合作伙伴");
        Supplier s2 = supplier("小米科技有限公司", "李主管", "13800001002", "li@xiaomi.com", "北京市海淀区", 4, "");
        Supplier s3 = supplier("京东供应链", "王经理", "13800001003", "wang@jd.com", "北京市亦庄", 4, "");
        supplierMapper.insert(s1); supplierMapper.insert(s2); supplierMapper.insert(s3);

        customer("北京朝阳科技城", "赵总", "13900002001", "zhao@chaoyang.com", "北京市朝阳区", "华北");
        customer("上海浦东电子市场", "钱经理", "13900002002", "qian@pudong.com", "上海市浦东新区", "华东");
        customer("广州天河数码广场", "孙老板", "13900002003", "sun@tianhe.com", "广州市天河区", "华南");

        Object[][] products = {
                {"P001", "华为Mate 60 Pro", "手机", "台", 5500, 6999, 20, "华为技术有限公司"},
                {"P002", "小米14 Ultra", "手机", "台", 4200, 5999, 15, "小米科技有限公司"},
                {"P003", "联想ThinkPad X1", "笔记本电脑", "台", 7200, 9999, 10, "京东供应链"},
                {"P004", "AirPods Pro 2", "耳机", "个", 1400, 1899, 30, "京东供应链"},
                {"P005", "iPad Air 5", "平板", "台", 3800, 4799, 15, "京东供应链"},
                {"P006", "索尼WH-1000XM5", "耳机", "个", 1800, 2499, 20, "京东供应链"},
                {"P007", "戴尔显示器U2723QE", "显示器", "台", 2800, 3999, 12, "京东供应链"},
                {"P008", "罗技MX Master 3S", "外设", "个", 450, 699, 40, "华为技术有限公司"},
        };
        Set<String> withInitStock = new HashSet<>(Arrays.asList("P001", "P003", "P006", "P008"));
        for (Object[] pd : products) {
            Product p = new Product();
            p.setCode((String) pd[0]); p.setName((String) pd[1]); p.setCategory((String) pd[2]);
            p.setUnit((String) pd[3]);
            p.setPurchasePrice(((Number) pd[4]).doubleValue());
            p.setSalePrice(((Number) pd[5]).doubleValue());
            p.setSafetyStock(((Number) pd[6]).intValue());
            p.setManufacturer((String) pd[7]);
            productMapper.insert(p);
            int qty = withInitStock.contains(p.getCode()) ? ((Number) pd[6]).intValue() * 3 : 0;
            Inventory inv = new Inventory();
            inv.setProductId(p.getId()); inv.setQuantity(qty);
            inventoryMapper.insert(inv);
            if (qty > 0) {
                InventoryLog log = new InventoryLog();
                log.setProductId(p.getId()); log.setChangeType("adjust"); log.setChangeQuantity(qty);
                log.setBeforeQuantity(0); log.setAfterQuantity(qty); log.setReferenceNo("INIT");
                log.setRemark("系统初始库存");
                logMapper.insert(log);
            }
        }
    }

    private Supplier supplier(String name, String cp, String phone, String email, String addr, int rating, String history) {
        Supplier s = new Supplier();
        s.setName(name); s.setContactPerson(cp); s.setPhone(phone); s.setEmail(email);
        s.setAddress(addr); s.setRating(rating); s.setCooperationHistory(history);
        return s;
    }

    private void customer(String name, String cp, String phone, String email, String addr, String region) {
        Customer c = new Customer();
        c.setName(name); c.setContactPerson(cp); c.setPhone(phone); c.setEmail(email);
        c.setAddress(addr); c.setRegion(region);
        customerMapper.insert(c);
    }
}
