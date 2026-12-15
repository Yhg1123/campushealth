package com.example.questionnaire.controller;

import com.example.questionnaire.common.Result;
import com.example.questionnaire.dto.QuestionRequest;
import com.example.questionnaire.service.QuestionnaireService;
import com.example.questionnaire.vo.QuestionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/questionnaires/{questionnaireId}/questions")
@RequiredArgsConstructor
@Tag(name = "题目管理", description = "问卷下题目和选项的基础接口")
public class QuestionController {

    private final QuestionnaireService questionnaireService;

    @GetMapping
    @Operation(summary = "查询问卷下的题目列表")
    public Result<List<QuestionVO>> list(@PathVariable Long questionnaireId) {
        return Result.success(questionnaireService.listQuestions(questionnaireId));
    }

    @GetMapping("/{questionId}")
    @Operation(summary = "查询题目详情（含选项）")
    public Result<QuestionVO> detail(@PathVariable Long questionnaireId,
                                     @PathVariable Long questionId) {
        return Result.success(questionnaireService.getQuestion(questionnaireId, questionId));
    }

    @PostMapping
    @Operation(summary = "新增题目", description = "只有草稿问卷可以新增题目")
    public Result<QuestionVO> create(@PathVariable Long questionnaireId,
                                     @Valid @RequestBody QuestionRequest request) {
        return Result.success(questionnaireService.addQuestion(questionnaireId, request));
    }

    @PutMapping("/{questionId}")
    @Operation(summary = "修改题目", description = "整体替换该题目的选项；只有草稿问卷可以修改")
    public Result<QuestionVO> update(@PathVariable Long questionnaireId,
                                     @PathVariable Long questionId,
                                     @Valid @RequestBody QuestionRequest request) {
        return Result.success(questionnaireService.updateQuestion(questionnaireId, questionId, request));
    }

    @DeleteMapping("/{questionId}")
    @Operation(summary = "删除题目", description = "同时删除该题目的选项；只有草稿问卷可以删除")
    public Result<Void> delete(@PathVariable Long questionnaireId,
                               @PathVariable Long questionId) {
        questionnaireService.deleteQuestion(questionnaireId, questionId);
        return Result.success();
    }
}
