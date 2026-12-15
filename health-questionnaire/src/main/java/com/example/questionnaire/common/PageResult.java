package com.example.questionnaire.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class PageResult<T> {

    @Schema(description = "当前页数据")
    private List<T> records;

    @Schema(description = "总记录数", example = "25")
    private long total;

    @Schema(description = "页码，从 1 开始", example = "1")
    private long page;

    @Schema(description = "每页条数", example = "10")
    private long size;
}
