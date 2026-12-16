package com.xunuo.erp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 企业进销存智能管理系统 - Java 企业级版本
 *
 * <p>技术栈：SpringBoot 3 + MyBatisPlus + MySQL</p>
 * <p>本版本与仓库中已有的 Python(Flask) 版本功能完全等价：
 * 15 张表、74 个 API 接口、12 个前端页面，前端零改动复用。</p>
 */
@SpringBootApplication
@MapperScan("com.xunuo.erp.mapper")
public class ErpApplication {

    public static void main(String[] args) {
        SpringApplication.run(ErpApplication.class, args);
        System.out.println("=".repeat(60));
        System.out.println("  企业进销存智能管理系统 Java 版 后端服务启动");
        System.out.println("  访问地址: http://localhost:8080");
        System.out.println("=".repeat(60));
    }
}
