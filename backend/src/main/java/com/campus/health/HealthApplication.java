package com.campus.health;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 高校学生健康管理系统 - 启动类
 */
@SpringBootApplication
@MapperScan("com.campus.health.mapper")
public class HealthApplication {

    public static void main(String[] args) {
        SpringApplication.run(HealthApplication.class, args);
        System.out.println("""
                ------------------------------------------------------------
                  高校学生健康管理系统后端启动成功
                  接口地址: http://localhost:8088/api
                ------------------------------------------------------------
                """);
    }
}
