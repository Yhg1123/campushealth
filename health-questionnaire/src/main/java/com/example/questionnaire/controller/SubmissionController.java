package com.example.questionnaire.controller;

import com.example.questionnaire.common.PageResult;
import com.example.questionnaire.common.Result;
import com.example.questionnaire.dto.SubmissionRequest;
import com.example.questionnaire.service.SubmissionService;
import com.example.questionnaire.vo.SubmissionDetailVO;
import com.example.questionnaire.vo.SubmissionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Validated
@Tag(name = "作答记录", description = "提交答卷、查询作答记录")
public class SubmissionController {

    private final SubmissionService submissionService;

    @PostMapping("/questionnaires/{questionnaireId}/submissions")
    @Operation(summary = "提交答卷", description = "只有已发布问卷可以提交；校验必答题和题型")
    public Result<SubmissionVO> submit(@PathVariable Long questionnaireId,
                                       @Valid @RequestBody SubmissionRequest request) {
        return Result.success(submissionService.submit(questionnaireId, request));
    }

    @GetMapping("/questionnaires/{questionnaireId}/submissions")
    @Operation(summary = "分页查询某问卷的作答记录")
    public Result<PageResult<SubmissionVO>> page(
            @PathVariable Long questionnaireId,
            @RequestParam(defaultValue = "1") @Min(1) long page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) long size) {
        return Result.success(submissionService.page(questionnaireId, page, size));
    }

    @GetMapping("/submissions/{recordId}")
    @Operation(summary = "查询单次作答详情", description = "按题目分组返回所选选项或文本答案")
    public Result<SubmissionDetailVO> detail(@PathVariable Long recordId) {
        return Result.success(submissionService.detail(recordId));
    }
}
