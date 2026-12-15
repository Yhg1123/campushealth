package com.example.questionnaire.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class QuestionnaireDetailVO {

    private Long id;
    private String title;
    private String description;
    private Integer status;
    private String statusText;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<QuestionVO> questions = new ArrayList<>();
}
