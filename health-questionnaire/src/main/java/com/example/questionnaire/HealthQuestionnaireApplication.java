package com.example.questionnaire;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.example.questionnaire.mapper")
public class HealthQuestionnaireApplication {

    public static void main(String[] args) {
        SpringApplication.run(HealthQuestionnaireApplication.class, args);
    }
}
