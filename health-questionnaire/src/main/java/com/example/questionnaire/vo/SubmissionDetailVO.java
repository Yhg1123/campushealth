package com.example.questionnaire.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class SubmissionDetailVO {

    private Long id;
    private Long questionnaireId;
    private String questionnaireTitle;
    private String respondent;
    private LocalDateTime submittedAt;
    private List<AnswerVO> answers = new ArrayList<>();
}
