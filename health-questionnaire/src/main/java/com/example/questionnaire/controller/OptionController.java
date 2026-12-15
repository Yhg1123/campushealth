package com.example.questionnaire.controller;

import com.example.questionnaire.common.Result;
import com.example.questionnaire.dto.OptionRequest;
import com.example.questionnaire.service.QuestionnaireService;
import com.example.questionnaire.vo.OptionVO;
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
@RequestMapping("/api/questionnaires/{questionnaireId}/questions/{questionId}/options")
@RequiredArgsConstructor
@Tag(name = "选项管理", description = "单选题、多选题选项的增删改查")
public class OptionController {

    private final QuestionnaireService questionnaireService;

    @GetMapping
    @Operation(summary = "查询题目下的选项列表")
    public Result<List<OptionVO>> list(@PathVariable Long questionnaireId,
                                       @PathVariable Long questionId) {
        return Result.success(questionnaireService.listOptions(questionnaireId, questionId));
    }

    @PostMapping
    @Operation(summary = "新增选项", description = "只有草稿问卷可以新增选项")
    public Result<OptionVO> create(@PathVariable Long questionnaireId,
                                   @PathVariable Long questionId,
                                   @Valid @RequestBody OptionRequest request) {
        return Result.success(questionnaireService.addOption(questionnaireId, questionId, request));
    }

    @PutMapping("/{optionId}")
    @Operation(summary = "修改选项", description = "只有草稿问卷可以修改选项")
    public Result<OptionVO> update(@PathVariable Long questionnaireId,
                                   @PathVariable Long questionId,
                                   @PathVariable Long optionId,
                                   @Valid @RequestBody OptionRequest request) {
        return Result.success(questionnaireService.updateOption(
                questionnaireId, questionId, optionId, request));
    }

    @DeleteMapping("/{optionId}")
    @Operation(summary = "删除选项", description = "选择题至少保留两个选项；只有草稿问卷可以删除")
    public Result<Void> delete(@PathVariable Long questionnaireId,
                               @PathVariable Long questionId,
                               @PathVariable Long optionId) {
        questionnaireService.deleteOption(questionnaireId, questionId, optionId);
        return Result.success();
    }
}
