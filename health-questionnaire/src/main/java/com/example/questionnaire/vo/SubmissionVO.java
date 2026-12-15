package com.example.questionnaire.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SubmissionVO {

    private Long id;
    private Long questionnaireId;
    private String respondent;
    private LocalDateTime submittedAt;
}
