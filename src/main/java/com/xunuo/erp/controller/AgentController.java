package com.xunuo.erp.controller;

import com.xunuo.erp.service.AgentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** AI 智能助手接口 */
@RestController
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;

    @PostMapping("/api/agent/ask")
    public Map<String, Object> ask(@RequestBody Map<String, Object> body) {
        String question = body.get("question") == null ? "" : String.valueOf(body.get("question"));
        return agentService.ask(question);
    }
}
