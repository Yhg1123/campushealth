package com.campus.health.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.health.common.RequireRole;
import com.campus.health.common.Result;
import com.campus.health.common.RoleConst;
import com.campus.health.common.UserContext;
import com.campus.health.dto.PageQuery;
import com.campus.health.dto.QuestionnaireDTO;
import com.campus.health.service.QuestionnaireService;
import com.campus.health.vo.QuestionnaireVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 问卷调查
 */
@RestController
@RequestMapping("/questionnaire")
@RequiredArgsConstructor
public class QuestionnaireController {

    private final QuestionnaireService questionnaireService;

    @GetMapping("/page")
    @RequireRole(RoleConst.ADMIN)
    public Result<Page<QuestionnaireVO>> page(PageQuery query) {
        return Result.ok(questionnaireService.pageQuery(query));
    }

    /** 学生端：可参与的问卷 */
    @GetMapping("/published")
    @RequireRole(RoleConst.STUDENT)
    public Result<List<QuestionnaireVO>> published() {
        return Result.ok(questionnaireService.listPublished(UserContext.userId()));
    }

    @GetMapping("/{id}")
    public Result<QuestionnaireVO> detail(@PathVariable Long id) {
        return Result.ok(questionnaireService.detail(id));
    }

    /** 新增 / 编辑问卷（含题目与选项） */
    @PostMapping
    @RequireRole(RoleConst.ADMIN)
    public Result<Long> save(@RequestBody QuestionnaireDTO dto) {
        return Result.ok("保存成功", questionnaireService.saveFull(dto));
    }

    /** 发布 / 关闭问卷 */
    @PutMapping("/{id}/status")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        questionnaireService.changeStatus(id, status);
        return Result.ok(status == 1 ? "问卷已发布" : "问卷已关闭", null);
    }

    @DeleteMapping("/{id}")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        questionnaireService.removeQuestionnaire(id);
        return Result.ok("删除成功", null);
    }
}
