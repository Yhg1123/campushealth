package com.example.questionnaire.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class AnswerVO {

    private Long questionId;
    private String questionTitle;
    private String type;
    private List<OptionVO> selectedOptions = new ArrayList<>();
    private String textAnswer;
}
