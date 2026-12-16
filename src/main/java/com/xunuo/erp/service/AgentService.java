package com.xunuo.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.xunuo.erp.common.ApiException;
import com.xunuo.erp.entity.Inventory;
import com.xunuo.erp.entity.Product;
import com.xunuo.erp.mapper.InventoryMapper;
import com.xunuo.erp.mapper.ProductMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

/** AI 智能助手：意图路由(白名单只读工具) + 本地答案 + 可选 OpenAI 兼容模型总结
 *  对应 Python 版 agent.py + ask_agent */
@Service
@RequiredArgsConstructor
public class AgentService {

    private final ProductMapper productMapper;
    private final InventoryMapper inventoryMapper;
    private final InventoryService inventoryService;
    private final StatsService statsService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${erp.ai.base-url:}") private String baseUrl;
    @Value("${erp.ai.api-key:}") private String apiKey;
    @Value("${erp.ai.model:}") private String model;

    /** 主入口：question -> answer */
    public Map<String, Object> ask(String question) {
        if (question == null || question.trim().isEmpty()) throw ApiException.badRequest("请输入问题");
        question = question.trim();
        if (question.length() > 200) throw ApiException.badRequest("问题长度不能超过200个字符");

        String normalized = question.toLowerCase();
        String toolName;
        Long productId = null;
        Map<String, Object> toolData;
        String description;

        // 意图路由（对应 _assistant_tool_for_question）
        if (containsAny(normalized, "销量排行", "销售排行", "卖得最好", "热销", "销售排名")) {
            toolName = "sales_rank";
        } else if (containsAny(normalized, "销售额", "营业额", "销售趋势", "近30天销售", "最近30天销售")) {
            toolName = "sales_summary";
        } else if (containsAny(normalized, "库存", "缺货", "补货")) {
            if (containsAny(normalized, "预警", "缺货", "低库存", "补货", "哪些商品")) {
                toolName = "inventory_alerts";
            } else {
                productId = null;
                for (Product p : productMapper.selectList(null)) {
                    String nm = p.getName() == null ? "" : p.getName().toLowerCase();
                    String cd = p.getCode() == null ? "" : p.getCode().toLowerCase();
                    if ((!nm.isEmpty() && normalized.contains(nm)) || (!cd.isEmpty() && normalized.contains(cd))) {
                        productId = p.getId(); break;
                    }
                }
                toolName = productId != null ? "product_stock" : "inventory_summary";
            }
        } else {
            toolName = "help";
        }

        // 组装工具数据
        switch (toolName) {
            case "inventory_alerts": {
                List<Map<String, Object>> alerts = inventoryService.getStockAlerts();
                List<Map<String, Object>> items = new ArrayList<>();
                for (Map<String, Object> a : alerts) {
                    Map<String, Object> it = new LinkedHashMap<>(a);
                    int safety = ((Number) a.get("safety_stock")).intValue();
                    int cur = ((Number) a.get("current_stock")).intValue();
                    it.put("suggested_replenishment", Math.max(0, safety * 2 - cur));
                    items.add(it);
                }
                toolData = new LinkedHashMap<>();
                toolData.put("items", items);
                toolData.put("formula", "建议补至安全库存的2倍");
                description = "读取低库存商品并估算补至安全库存2倍的数量";
                break;
            }
            case "product_stock": {
                Product p = productMapper.selectById(productId);
                Inventory inv = inventoryMapper.selectOne(
                        new LambdaQueryWrapper<Inventory>().eq(Inventory::getProductId, productId));
                int qty = inv == null ? 0 : (inv.getQuantity() == null ? 0 : inv.getQuantity());
                int safety = p.getSafetyStock() == null ? 0 : p.getSafetyStock();
                Map<String, Object> prod = new LinkedHashMap<>();
                prod.put("product_id", p.getId());
                prod.put("product_name", p.getName());
                prod.put("product_code", p.getCode());
                prod.put("unit", p.getUnit() == null ? "" : p.getUnit());
                prod.put("current_stock", qty);
                prod.put("safety_stock", safety);
                prod.put("status", com.xunuo.erp.util.DtoUtil.stockStatus(qty, safety));
                toolData = new LinkedHashMap<>();
                toolData.put("product", prod);
                description = "读取指定商品的实时库存和安全库存";
                break;
            }
            case "inventory_summary": {
                long productCount = productMapper.selectCount(null);
                int alertCount = inventoryService.getStockAlerts().size();
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("product_count", productCount);
                m.put("alert_count", alertCount);
                m.put("inventory_value", statsService.agentInventoryValue());
                toolData = m;
                description = "读取商品总数、库存预警数量和库存估值";
                break;
            }
            case "sales_rank": {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("items", statsService.agentSalesRankData());
                m.put("scope", "系统累计已发货及已完成销售订单");
                toolData = m;
                description = "查询累计商品销量排行";
                break;
            }
            case "sales_summary": {
                toolData = statsService.agentSalesSummaryData();
                description = "汇总近30天已发货或已完成销售订单";
                break;
            }
            default: {
                toolName = "help";
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("available", Arrays.asList("库存预警与补货建议", "指定商品实时库存", "商品销量排行", "近30天销售额"));
                toolData = m;
                description = "展示可查询的问题类型";
            }
        }

        Answer answer = createAnswer(question, toolName, toolData);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("answer", answer.text);
        res.put("mode", answer.mode);
        Map<String, Object> tool = new LinkedHashMap<>();
        tool.put("name", toolName);
        tool.put("description", description);
        res.put("tool", tool);
        res.put("evidence", toolData);
        res.put("warning", answer.warning);
        res.put("read_only", true);
        return res;
    }

    private static class Answer { final String text, mode, warning; Answer(String t, String m, String w) { text = t; mode = m; warning = w; } }

    /** 回答层：本地白名单答案；可选外部模型 */
    private Answer createAnswer(String question, String toolName, Map<String, Object> data) {
        String local = localAnswer(toolName, data);
        boolean configured = !baseUrl.isBlank() && !apiKey.isBlank() && !model.isBlank();
        if (!configured) return new Answer(local, "本地工具助手", null);

        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", model);
            payload.put("temperature", 0.2);
            List<Map<String, Object>> messages = new ArrayList<>();
            Map<String, Object> sys = new LinkedHashMap<>();
            sys.put("role", "system");
            sys.put("content", "你是企业进销存只读分析助手。只根据用户问题和系统工具返回的JSON数据回答；不得编造数字。库存建议必须说明是参考建议，不得声称已创建订单、审批、收付款或修改库存。用简洁中文回答，若证据不足就明确说明。");
            messages.add(sys);
            Map<String, Object> userMsg = new LinkedHashMap<>();
            userMsg.put("role", "user");
            Map<String, Object> evidence = new LinkedHashMap<>();
            evidence.put("question", question);
            evidence.put("tool", toolName);
            evidence.put("evidence", data);
            userMsg.put("content", objectMapper.writeValueAsString(evidence));
            messages.add(userMsg);
            payload.put("messages", messages);

            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl.replaceAll("/+$", "") + "/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .timeout(Duration.ofSeconds(15))
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            int status = resp.statusCode();
            String body = resp.body();
            if (status == 402) return new Answer(local, "本地工具助手", "中转站余额或调用额度不足，请充值后再试。");
            if (status == 401 || status == 403) return new Answer(local, "本地工具助手", "中转站鉴权失败（HTTP " + status + "），请检查 API Key 和模型权限。");
            if (status == 404) return new Answer(local, "本地工具助手", "中转站接口或模型不存在（HTTP 404），请检查 Base URL 和模型 ID。");
            if (status == 429) return new Answer(local, "本地工具助手", "中转站限流（HTTP 429），请稍后重试或检查账号限额。");
            Map<?, ?> root = objectMapper.readValue(body, Map.class);
            if (root.get("error") != null) return new Answer(local, "本地工具助手", "中转站调用失败，请检查配置后重试。");
            List<?> choices = (List<?>) root.get("choices");
            Map<?, ?> first = (Map<?, ?>) choices.get(0);
            Map<?, ?> message = (Map<?, ?>) first.get("message");
            String answer = String.valueOf(message.get("content")).trim();
            if (answer.isEmpty()) throw new RuntimeException("empty model response");
            return new Answer(answer, "AI模型+本地工具", null);
        } catch (Exception e) {
            String detail = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
            String warning;
            if (detail.contains("timeout") || detail.contains("connect")) {
                warning = "无法连接中转站或请求超时（15秒），请检查 Base URL 和网络后重试。";
            } else {
                warning = "中转站返回了无法识别的响应格式，请确认其兼容 OpenAI Chat Completions。";
            }
            return new Answer(local, "本地工具助手", warning);
        }
    }

    @SuppressWarnings("unchecked")
    private String localAnswer(String toolName, Map<String, Object> data) {
        if ("inventory_alerts".equals(toolName)) {
            List<Map<String, Object>> items = (List<Map<String, Object>>) data.get("items");
            if (items == null || items.isEmpty()) return "当前没有低于安全库存的商品。";
            StringBuilder sb = new StringBuilder("库存预警：");
            int n = Math.min(8, items.size());
            for (int i = 0; i < n; i++) {
                Map<String, Object> it = items.get(i);
                if (i > 0) sb.append("；");
                sb.append(it.get("product_name")).append("（库存").append(it.get("current_stock"))
                        .append("，安全库存").append(it.get("safety_stock"))
                        .append("，建议补货").append(it.get("suggested_replenishment")).append("）");
            }
            sb.append("。建议补货量按补至安全库存的2倍估算，请结合采购计划确认。");
            return sb.toString();
        }
        if ("product_stock".equals(toolName)) {
            Map<String, Object> it = (Map<String, Object>) data.get("product");
            return it.get("product_name") + "（编码" + it.get("product_code") + "）当前库存" + it.get("current_stock")
                    + " " + it.get("unit") + "，安全库存" + it.get("safety_stock") + "，状态：" + it.get("status") + "。";
        }
        if ("inventory_summary".equals(toolName)) {
            return "当前共有" + data.get("product_count") + "种商品，其中" + data.get("alert_count")
                    + "种低于安全库存，库存总值约为¥" + String.format("%.2f", data.get("inventory_value")) + "。";
        }
        if ("sales_rank".equals(toolName)) {
            List<Map<String, Object>> items = (List<Map<String, Object>>) data.get("items");
            if (items == null || items.isEmpty()) return "目前没有已发货或已完成的销售记录，暂时无法生成销量排行。";
            StringBuilder sb = new StringBuilder("销量排行（系统累计口径）：");
            int n = Math.min(5, items.size());
            for (int i = 0; i < n; i++) {
                Map<String, Object> it = items.get(i);
                sb.append(i + 1).append(". ").append(it.get("product_name"))
                        .append("，销量").append(it.get("total_quantity"))
                        .append("，销售额¥").append(String.format("%.2f", it.get("total_amount"))).append("；");
            }
            return sb.toString();
        }
        if ("sales_summary".equals(toolName)) {
            return "最近30天（按订单更新时间统计）已发货或已完成订单" + data.get("order_count")
                    + "笔，销售额¥" + String.format("%.2f", data.get("sales_amount")) + "。";
        }
        return "我可以查询库存预警、商品库存、销量排行和近30天销售概况。请换一种问法。";
    }

    private static boolean containsAny(String text, String... words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }
}
