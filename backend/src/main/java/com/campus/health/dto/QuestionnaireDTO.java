package com.campus.health.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 问卷编辑（含题目与选项）
 */
@Data
public class QuestionnaireDTO {

    private Long id;
    private String title;
    private String description;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
    private Integer needAudit;
    private List<QuestionItem> questions;

    @Data
    public static class QuestionItem {
        private Long id;
        private String title;
        /** 1 单选 2 多选 3 简答 */
        private Integer type;
        private Integer sort;
        private Integer required;
        private List<OptionItem> options;
    }

    @Data
    public static class OptionItem {
        private Long id;
        private String content;
        private Integer sort;
    }
}
