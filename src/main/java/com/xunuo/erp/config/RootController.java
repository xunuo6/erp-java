package com.xunuo.erp.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 根路径转发到前端首页。
 *
 * WebConfig 通过自定义 file:frontend/ 位置托管前端静态资源，而 Spring Boot 的
 * 欢迎页映射（WelcomePageHandlerMapping）只扫描默认 classpath 目录，不会为自定义
 * 位置自动注册 "/"。因此这里显式把 "/" 转发到 /index.html，避免访问根路径时
 * 落到 404 兜底返回 {"error":"接口不存在"}。
 */
@Controller
public class RootController {

    @GetMapping("/")
    public String index() {
        return "forward:/index.html";
    }
}
