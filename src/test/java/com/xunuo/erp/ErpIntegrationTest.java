package com.xunuo.erp;

import com.xunuo.erp.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 离线集成测试：用 H2(MySQL兼容模式) 跑通核心业务链路。
 * 覆盖：商品创建 + 库存初始化、采购入库(+库存)、销售发货(-库存+成本快照)、
 *       库存不足回滚、统计报表、AI 助手。等价复刻 Python 版 test_app.py 的核心用例。
 */
@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ErpIntegrationTest {

    @Autowired PartnerService partnerService;
    @Autowired ProductService productService;
    @Autowired PurchaseService purchaseService;
    @Autowired SalesService salesService;
    @Autowired InventoryService inventoryService;
    @Autowired StatsService statsService;
    @Autowired AgentService agentService;

    private static Long supplierId, customerId, productId;

    @Test @Order(1)
    void t1_setupPartners() {
        Map<String, Object> s = partnerService.createSupplier(Map.of("name", "测试供应商", "rating", 5));
        supplierId = ((Number) s.get("id")).longValue();
        Map<String, Object> c = partnerService.createCustomer(Map.of("name", "测试客户", "region", "华南"));
        customerId = ((Number) c.get("id")).longValue();
        assertNotNull(supplierId);
        assertNotNull(customerId);
    }

    @Test @Order(2)
    void t2_createProductWithInitialStock() {
        Map<String, Object> p = new HashMap<>();
        p.put("code", "T001");
        p.put("name", "测试商品");
        p.put("purchase_price", 10.0);
        p.put("sale_price", 15.0);
        p.put("safety_stock", 5);
        p.put("initial_stock", 100);
        Map<String, Object> res = productService.create(p);
        productId = ((Number) res.get("id")).longValue();
        assertEquals(100, res.get("current_stock"));
        assertEquals("正常", res.get("stock_status"));
    }

    @Test @Order(3)
    void t3_purchaseFlowAddsStock() {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("product_id", productId);
        item.put("quantity", 10);
        item.put("unit_price", 10.0);
        Map<String, Object> orderData = new LinkedHashMap<>();
        orderData.put("supplier_id", supplierId);
        orderData.put("items", List.of(item));
        Map<String, Object> order = purchaseService.create(orderData);
        Long oid = ((Number) order.get("id")).longValue();
        assertEquals(100.0, order.get("total_amount"));

        purchaseService.approve(oid);
        purchaseService.pay(oid);
        purchaseService.receive(oid);

        // 采购入库后库存应为 110
        Map<String, Object> prod = productService.list(1, 20);
        @SuppressWarnings("unchecked") List<Map<String, Object>> data = (List<Map<String, Object>>) prod.get("data");
        Map<String, Object> found = data.stream().filter(x -> x.get("id").equals(productId)).findFirst().orElseThrow();
        assertEquals(110, found.get("current_stock"));
    }

    @Test @Order(4)
    void t4_salesFlowDeductsStockAndSnapshotsCost() {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("product_id", productId);
        item.put("quantity", 5);
        item.put("unit_price", 15.0);
        Map<String, Object> orderData = new LinkedHashMap<>();
        orderData.put("customer_id", customerId);
        orderData.put("items", List.of(item));
        Map<String, Object> order = salesService.create(orderData);
        Long oid = ((Number) order.get("id")).longValue();

        // 成本快照 = 下单时采购价 10
        @SuppressWarnings("unchecked") List<Map<String, Object>> items = (List<Map<String, Object>>) order.get("items");
        assertEquals(10.0, items.get(0).get("cost_price"));

        salesService.confirm(oid);
        salesService.collect(oid);
        salesService.ship(oid);

        Map<String, Object> prod = productService.list(1, 20);
        @SuppressWarnings("unchecked") List<Map<String, Object>> data = (List<Map<String, Object>>) prod.get("data");
        Map<String, Object> found = data.stream().filter(x -> x.get("id").equals(productId)).findFirst().orElseThrow();
        assertEquals(105, found.get("current_stock"));
    }

    @Test @Order(5)
    void t5_shortStockRollback() {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("product_id", productId);
        item.put("quantity", 99999);
        item.put("unit_price", 15.0);
        Map<String, Object> orderData = new LinkedHashMap<>();
        orderData.put("customer_id", customerId);
        orderData.put("items", List.of(item));
        Map<String, Object> order = salesService.create(orderData);
        Long oid = ((Number) order.get("id")).longValue();
        salesService.confirm(oid);
        salesService.collect(oid);

        assertThrows(Exception.class, () -> salesService.ship(oid));

        // 库存应保持不变 105
        Map<String, Object> prod = productService.list(1, 20);
        @SuppressWarnings("unchecked") List<Map<String, Object>> data = (List<Map<String, Object>>) prod.get("data");
        Map<String, Object> found = data.stream().filter(x -> x.get("id").equals(productId)).findFirst().orElseThrow();
        assertEquals(105, found.get("current_stock"));
    }

    @Test @Order(6)
    void t6_statsAndAgent() {
        assertNotNull(statsService.dashboard());
        assertNotNull(statsService.salesRank());
        assertNotNull(statsService.salesTrend("day", null, null));
        assertNotNull(statsService.profitProducts(8, null, null));
        assertNotNull(statsService.customerReconciliation(8));
        Map<String, Object> ans = agentService.ask("库存预警");
        assertEquals("本地工具助手", ans.get("mode"));
        assertEquals(Boolean.TRUE, ans.get("read_only"));
    }
}
