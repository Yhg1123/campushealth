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
import com.campus.health.mapper.HealthRecordMapper;
import com.campus.health.vo.HealthRecordVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 健康档案管理
 */
@Service
@RequiredArgsConstructor
public class HealthRecordService extends ServiceImpl<HealthRecordMapper, HealthRecord> {

    private final UserLookupService lookupService;
    private final HealthRatingService healthRatingService;

    public Page<HealthRecordVO> pageQuery(PageQuery query) {
        LambdaQueryWrapper<HealthRecord> wrapper = Wrappers.<HealthRecord>lambdaQuery()
                .eq(query.getStudentId() != null, HealthRecord::getStudentId, query.getStudentId());
        if (StringUtils.hasText(query.getKeyword())) {
            List<Long> ids = lookupService.studentIdsByKeyword(query.getKeyword());
            if (ids.isEmpty()) {
                return new Page<>(query.getPageNum(), query.getPageSize(), 0);
            }
            wrapper.in(HealthRecord::getStudentId, ids);
        }
        wrapper.orderByDesc(HealthRecord::getCheckupDate).orderByDesc(HealthRecord::getId);
        Page<HealthRecord> source = page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        Page<HealthRecordVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(toVOList(source.getRecords()));
        return result;
    }

    /** 学生本人的健康档案列表（按体检日期倒序） */
    public List<HealthRecordVO> listOfStudent(Long studentId) {
        List<HealthRecord> records = list(Wrappers.<HealthRecord>lambdaQuery()
                .eq(HealthRecord::getStudentId, studentId)
                .orderByDesc(HealthRecord::getCheckupDate)
                .orderByDesc(HealthRecord::getId));
        return toVOList(records);
    }

    public HealthRecordVO detail(Long id) {
        HealthRecord record = getById(id);
        if (record == null) {
            throw new BusinessException("体检记录不存在");
        }
        return toVOList(List.of(record)).get(0);
    }

    /** 新增 / 更新体检记录，并自动重算健康评级 */
    public HealthRecord saveRecord(HealthRecord record, Long doctorId) {
        if (record.getStudentId() == null) {
            throw new BusinessException("请选择学生");
        }
        if (record.getHeight() != null && record.getWeight() != null && record.getHeight() > 0) {
            double bmi = record.getWeight() / Math.pow(record.getHeight() / 100, 2);
            record.setBmi(Math.round(bmi * 10) / 10.0);
        }
        saveOrUpdate(record);
        healthRatingService.generateForRecord(record, doctorId);
        return record;
    }

    public void removeRecord(Long id) {
        healthRatingService.removeByRecord(id);
        removeById(id);
    }

    private List<HealthRecordVO> toVOList(List<HealthRecord> records) {
        if (records.isEmpty()) {
            return List.of();
        }
        Map<Long, Student> students = lookupService.studentMap(records.stream().map(HealthRecord::getStudentId).toList());
        Map<Long, String> hospitals = lookupService.hospitalNameMap(records.stream().map(HealthRecord::getHospitalId).toList());
        Map<Long, HealthRating> ratings = healthRatingService.list(Wrappers.<HealthRating>lambdaQuery()
                        .in(HealthRating::getRecordId, records.stream().map(HealthRecord::getId).toList()))
                .stream().collect(Collectors.toMap(HealthRating::getRecordId, r -> r, (a, b) -> a));
        return records.stream().map(item -> {
            HealthRecordVO vo = new HealthRecordVO();
            BeanUtils.copyProperties(item, vo);
            Student student = students.get(item.getStudentId());
            if (student != null) {
                vo.setStudentName(student.getName());
                vo.setStudentNo(student.getStudentNo());
                vo.setCollege(student.getCollege());
                vo.setClassName(student.getClassName());
            }
            vo.setHospitalName(hospitals.get(item.getHospitalId()));
            HealthRating rating = ratings.get(item.getId());
            if (rating != null) {
                vo.setRatingLevel(rating.getLevel());
                vo.setRatingScore(rating.getScore());
            }
            return vo;
        }).toList();
    }
}
