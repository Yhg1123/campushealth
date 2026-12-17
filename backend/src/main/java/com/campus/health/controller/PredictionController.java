package com.campus.health.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.health.common.BusinessException;
import com.campus.health.common.RequireRole;
import com.campus.health.common.BusinessException;
import com.campus.health.common.Result;
import com.campus.health.common.BusinessException;
import com.campus.health.common.RoleConst;
import com.campus.health.common.BusinessException;
import com.campus.health.common.UserContext;
import com.campus.health.common.BusinessException;
import com.campus.health.dto.PageQuery;
import com.campus.health.common.BusinessException;
import com.campus.health.service.PredictionService;
import com.campus.health.common.BusinessException;
import com.campus.health.vo.PredictionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 病情预测
 */
@RestController
@RequestMapping("/prediction")
@RequiredArgsConstructor
public class PredictionController {

    private final PredictionService predictionService;

    /** 仅试算，不落库 */
    @PostMapping("/analyze")
    public Result<PredictionService.AnalyzeResult> analyze(@RequestParam String symptoms) {
        return Result.ok(predictionService.analyze(symptoms));
    }

    /** 学生执行预测并保存记录 */
    @PostMapping
    @RequireRole(RoleConst.STUDENT)
    public Result<PredictionService.AnalyzeResult> predict(@RequestParam String symptoms) {
        var prediction = predictionService.predict(UserContext.userId(), symptoms);
        return Result.ok("预测完成",
                new PredictionService.AnalyzeResult(prediction.getDiseaseName(), prediction.getProbability(),
                        prediction.getRiskLevel(), prediction.getDepartment(), prediction.getSuggestion()));
    }

    @GetMapping("/page")
    public Result<Page<PredictionVO>> page(PageQuery query) {
        if (RoleConst.STUDENT.equals(UserContext.role())) {
            query.setStudentId(UserContext.userId());
        }
        return Result.ok(predictionService.pageQuery(query));
    }

    /** 高风险预警（管理员 / 医生） */
    @GetMapping("/high-risk")
    @RequireRole({RoleConst.ADMIN, RoleConst.DOCTOR})
    public Result<List<PredictionVO>> highRisk() {
        return Result.ok(predictionService.highRiskList());
    }

    @DeleteMapping("/{id}")
    @RequireRole(RoleConst.ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        if (!predictionService.removeById(id)) {
            throw new BusinessException(404, "记录不存在或已被删除");
        }
        return Result.ok("删除成功", null);
    }
}
