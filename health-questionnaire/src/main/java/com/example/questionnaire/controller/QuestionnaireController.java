package com.example.questionnaire.controller;

import com.example.questionnaire.common.PageResult;
import com.example.questionnaire.common.Result;
import com.example.questionnaire.dto.QuestionnaireCreateRequest;
import com.example.questionnaire.dto.QuestionnaireUpdateRequest;
import com.example.questionnaire.dto.StatusUpdateRequest;
import com.example.questionnaire.service.QuestionnaireService;
import com.example.questionnaire.vo.QuestionnaireDetailVO;
import com.example.questionnaire.vo.QuestionnaireSummaryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/questionnaires")
@RequiredArgsConstructor
@Validated
@Tag(name = "问卷管理", description = "问卷的创建、查询、修改、删除与状态流转")
public class QuestionnaireController {

    private final QuestionnaireService questionnaireService;

    @PostMapping
    @Operation(summary = "创建问卷", description = "可同时创建题目和选项，新问卷默认为草稿状态")
    public Result<Long> create(@Valid @RequestBody QuestionnaireCreateRequest request) {
        return Result.success(questionnaireService.create(request));
    }

    @GetMapping
    @Operation(summary = "分页查询问卷", description = "支持按状态筛选、按标题关键字模糊查询")
    public Result<PageResult<QuestionnaireSummaryVO>> page(
            @RequestParam(defaultValue = "1") @Min(1) long page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) long size,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword) {
        return Result.success(questionnaireService.page(page, size, status, keyword));
    }

    @GetMapping("/{id}")
    @Operation(summary = "查询问卷详情", description = "返回题目和选项，按排序字段升序")
    public Result<QuestionnaireDetailVO> detail(@PathVariable Long id) {
        return Result.success(questionnaireService.detail(id));
    }

    @GetMapping("/{id}/published")
    @Operation(summary = "查询已发布问卷详情（Redis 缓存）",
            description = "先读 Redis，未命中再查 MySQL 并回填；修改/发布/关闭/删除时清缓存")
    public Result<QuestionnaireDetailVO> publishedDetail(@PathVariable Long id) {
        return Result.success(questionnaireService.publishedDetail(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "修改问卷基础信息")
    public Result<QuestionnaireDetailVO> update(@PathVariable Long id,
                                                @Valid @RequestBody QuestionnaireUpdateRequest request) {
        return Result.success(questionnaireService.update(id, request));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "更新问卷状态", description = "0 草稿 -> 1 已发布 -> 2 已关闭，不允许回退")
    public Result<QuestionnaireDetailVO> updateStatus(@PathVariable Long id,
                                                      @Valid @RequestBody StatusUpdateRequest request) {
        return Result.success(questionnaireService.updateStatus(id, request.getStatus()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除问卷", description = "只有草稿状态的问卷可以删除")
    public Result<Void> delete(@PathVariable Long id) {
        questionnaireService.delete(id);
        return Result.success();
    }
}
