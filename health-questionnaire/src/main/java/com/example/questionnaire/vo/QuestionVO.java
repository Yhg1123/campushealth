package com.example.questionnaire.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class QuestionVO {

    private Long id;
    private String type;
    private String title;
    private Boolean required;
    private Integer sortOrder;
    private List<OptionVO> options = new ArrayList<>();
}
