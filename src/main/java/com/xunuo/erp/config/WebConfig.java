package com.xunuo.erp.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 配置：
 * 1. 全局跨域（对应 Python 版 CORS(app)）
 * 2. 静态资源托管前端（本仓库自带 frontend/ 目录，独立即可运行）
 *    通过 frontend.dir 环境变量或系统属性指定前端目录，默认 frontend（项目内）
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String frontendDir = System.getProperty("frontend.dir", "frontend");
        if (!frontendDir.endsWith("/") && !frontendDir.endsWith("\\")) {
            frontendDir += "/";
        }
        registry.addResourceHandler("/**")
                .addResourceLocations("file:" + frontendDir)
                .resourceChain(true);
    }
}
