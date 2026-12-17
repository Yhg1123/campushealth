package com.campus.health.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.health.common.RequireRole;
import com.campus.health.common.Result;
import com.campus.health.common.RoleConst;
import com.campus.health.common.UserContext;
import com.campus.health.dto.AuditDTO;
import com.campus.health.dto.PageQuery;
import com.campus.health.dto.SurveySubmitDTO;
import com.campus.health.service.SurveyAnswerService;
import com.campus.health.vo.SurveyAnswerVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 问卷回答
 */
@RestController
@RequestMapping("/survey-answer")
@RequiredArgsConstructor
public class SurveyAnswerController {

    private final SurveyAnswerService surveyAnswerService;

    /** 学生提交问卷 */
    @PostMapping("/submit")
    @RequireRole(RoleConst.STUDENT)
    public Result<Void> submit(@Valid @RequestBody SurveySubmitDTO dto) {
        surveyAnswerService.submit(dto, UserContext.userId());
        return Result.ok("问卷提交成功", null);
    }

    /** 我的问卷回答 */
    @GetMapping("/mine")
    @RequireRole(RoleConst.STUDENT)
    public Result<List<SurveyAnswerVO>> mine() {
        return Result.ok(surveyAnswerService.listOfStudent(UserContext.userId()));
    }

    /** 问卷回答列表（管理员 / 医生） */
    @GetMapping("/page")
    @RequireRole({RoleConst.ADMIN, RoleConst.DOCTOR})
    public Result<Page<SurveyAnswerVO>> page(PageQuery query) {
        return Result.ok(surveyAnswerService.pageQuery(query));
    }

    /** 医生审核问卷回答 */
    @PutMapping("/audit")
    @RequireRole({RoleConst.ADMIN, RoleConst.DOCTOR})
    public Result<Void> audit(@RequestBody AuditDTO dto) {
        surveyAnswerService.audit(dto, UserContext.get());
        return Result.ok("审核完成", null);
    }
}
