package com.example.questionnaire.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI healthQuestionnaireOpenApi() {
        return new OpenAPI().info(new Info()
                .title("健康问卷模块 API")
                .version("1.0.0")
                .description("问卷、题目、选项及回答记录的数据模型与基础接口"));
    }
}
