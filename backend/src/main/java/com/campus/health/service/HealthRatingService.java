package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.BusinessException;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.HealthRating;
import com.campus.health.entity.HealthRecord;
import com.campus.health.entity.Student;
import com.campus.health.mapper.HealthRatingMapper;
import com.campus.health.mapper.HealthRecordMapper;
import com.campus.health.vo.HealthRatingVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 健康评级：根据体检数据自动计算得分与等级
 */
@Service
@RequiredArgsConstructor
public class HealthRatingService extends ServiceImpl<HealthRatingMapper, HealthRating> {

    private final UserLookupService lookupService;
    private final HealthRecordMapper healthRecordMapper;

    public Page<HealthRatingVO> pageQuery(PageQuery query) {
        LambdaQueryWrapper<HealthRating> wrapper = Wrappers.<HealthRating>lambdaQuery()
                .eq(query.getStudentId() != null, HealthRating::getStudentId, query.getStudentId());
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            List<Long> ids = lookupService.studentIdsByKeyword(query.getKeyword());
            if (ids.isEmpty()) {
                return new Page<>(query.getPageNum(), query.getPageSize(), 0);
            }
            wrapper.in(HealthRating::getStudentId, ids);
        }
        wrapper.orderByDesc(HealthRating::getCreateTime);
        Page<HealthRating> source = page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        Page<HealthRatingVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(toVOList(source.getRecords()));
        return result;
    }

    /** 学生本人的最新评级 */
    public HealthRatingVO latestOfStudent(Long studentId) {
        List<HealthRating> list = list(Wrappers.<HealthRating>lambdaQuery()
                .eq(HealthRating::getStudentId, studentId)
                .orderByDesc(HealthRating::getCreateTime)
                .last("limit 1"));
        if (list.isEmpty()) {
            return null;
        }
        return toVOList(list).get(0);
    }

    /**
     * 为一条体检记录生成 / 更新评级
     */
    public HealthRating generateForRecord(HealthRecord record, Long doctorId) {
        if (record == null || record.getId() == null) {
            throw new BusinessException("体检记录不存在");
        }
        Result result = evaluate(record);
        HealthRating rating = getOne(Wrappers.<HealthRating>lambdaQuery()
                .eq(HealthRating::getRecordId, record.getId())
                .last("limit 1"), false);
        if (rating == null) {
            rating = new HealthRating();
            rating.setStudentId(record.getStudentId());
            rating.setRecordId(record.getId());
        }
        rating.setLevel(result.level());
        rating.setScore(result.score());
        rating.setSuggestion(result.suggestion());
        rating.setDoctorId(doctorId);
        saveOrUpdate(rating);
        return rating;
    }

    public void removeByRecord(Long recordId) {
        remove(Wrappers.<HealthRating>lambdaQuery().eq(HealthRating::getRecordId, recordId));
    }

    /**
     * 评分模型：BMI 30 分 + 血压 25 分 + 心率 20 分 + 血糖 15 分 + 视力 10 分
     */
    public Result evaluate(HealthRecord record) {
        int score = 0;
        List<String> tips = new ArrayList<>();

        Double bmi = record.getBmi();
        if (bmi == null && record.getHeight() != null && record.getWeight() != null && record.getHeight() > 0) {
            bmi = record.getWeight() / Math.pow(record.getHeight() / 100, 2);
        }
        if (bmi != null) {
            if (bmi >= 18.5 && bmi < 24) {
                score += 30;
            } else if ((bmi >= 17 && bmi < 18.5) || (bmi >= 24 && bmi < 28)) {
                score += 22;
                tips.add(bmi < 18.5 ? "体重偏轻，建议加强营养摄入" : "体重超标，建议控制饮食并增加有氧运动");
            } else {
                score += 12;
                tips.add(bmi < 17 ? "体重明显偏轻，建议就医评估营养状况" : "肥胖，建议制定减重计划");
            }
        }

        Integer systolic = null;
        Integer diastolic = null;
        if (record.getBloodPressure() != null && record.getBloodPressure().contains("/")) {
            try {
                String[] parts = record.getBloodPressure().split("/");
                systolic = Integer.parseInt(parts[0].trim());
                diastolic = Integer.parseInt(parts[1].trim());
            } catch (NumberFormatException ignored) {
                systolic = null;
            }
        }
        if (systolic != null && diastolic != null) {
            if (systolic >= 90 && systolic < 140 && diastolic >= 60 && diastolic < 90) {
                score += 25;
            } else if (systolic < 160 && diastolic < 100) {
                score += 16;
                tips.add("血压处于临界偏高状态，建议低盐饮食并监测血压");
            } else {
                score += 8;
                tips.add("血压异常，建议尽快到医院心内科复查");
            }
        }

        if (record.getHeartRate() != null) {
            int hr = record.getHeartRate();
            if (hr >= 60 && hr <= 100) {
                score += 20;
            } else if ((hr >= 50 && hr < 60) || (hr > 100 && hr <= 110)) {
                score += 13;
                tips.add("心率略偏离正常区间，建议规律作息后复测");
            } else {
                score += 7;
                tips.add("心率异常，建议做心电图检查");
            }
        }

        if (record.getBloodSugar() != null) {
            double sugar = record.getBloodSugar();
            if (sugar >= 3.9 && sugar <= 6.1) {
                score += 15;
            } else if (sugar < 7.0) {
                score += 10;
                tips.add("血糖偏高，建议减少高糖饮食");
            } else {
                score += 5;
                tips.add("血糖明显偏高，建议内分泌科就诊");
            }
        }

        Double vision = null;
        if (record.getVisionLeft() != null && record.getVisionRight() != null) {
            vision = Math.min(record.getVisionLeft(), record.getVisionRight());
        }
        if (vision != null) {
            if (vision >= 4.8) {
                score += 10;
            } else if (vision >= 4.5) {
                score += 7;
                tips.add("视力轻度下降，注意用眼卫生");
            } else if (vision >= 4.0) {
                score += 4;
                tips.add("视力下降明显，建议验光配镜");
            } else {
                score += 2;
                tips.add("视力严重下降，建议眼科就诊");
            }
        }

        String level;
        if (score >= 85) {
            level = "A";
            tips.add(0, "身体状况良好，请继续保持规律作息与适量运动");
        } else if (score >= 70) {
            level = "B";
            tips.add(0, "身体状况较好，个别指标需要关注");
        } else if (score >= 55) {
            level = "C";
            tips.add(0, "健康状况一般，建议按建议改善生活方式");
        } else {
            level = "D";
            tips.add(0, "多项指标异常，建议尽快到医院做进一步检查");
        }
        return new Result(level, score, String.join("；", tips));
    }

    public record Result(String level, Integer score, String suggestion) {
    }

    private List<HealthRatingVO> toVOList(List<HealthRating> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, Student> students = lookupService.studentMap(list.stream().map(HealthRating::getStudentId).toList());
        return list.stream().map(item -> {
            HealthRatingVO vo = new HealthRatingVO();
            BeanUtils.copyProperties(item, vo);
            Student student = students.get(item.getStudentId());
            if (student != null) {
                vo.setStudentName(student.getName());
                vo.setStudentNo(student.getStudentNo());
                vo.setCollege(student.getCollege());
            }
            if (item.getRecordId() != null) {
                HealthRecord record = healthRecordMapper.selectById(item.getRecordId());
                if (record != null && record.getCheckupDate() != null) {
                    vo.setCheckupDate(record.getCheckupDate().toString());
                }
            }
            return vo;
        }).toList();
    }
}
