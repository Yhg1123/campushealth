package com.example.questionnaire.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class QuestionnaireSummaryVO {

    private Long id;
    private String title;
    private String description;
    private Integer status;
    private String statusText;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
