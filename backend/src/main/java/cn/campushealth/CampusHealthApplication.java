package cn.campushealth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

// 功能模块 · 前后端项目框架与开发环境配置
@SpringBootApplication
@EnableScheduling
public class CampusHealthApplication {
    public static void main(String[] args) { SpringApplication.run(CampusHealthApplication.class, args); }
}
