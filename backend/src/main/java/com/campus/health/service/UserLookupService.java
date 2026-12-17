package com.campus.health.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.health.entity.CheckupType;
import com.campus.health.entity.Doctor;
import com.campus.health.entity.Hospital;
import com.campus.health.entity.Student;
import com.campus.health.mapper.CheckupTypeMapper;
import com.campus.health.mapper.DoctorMapper;
import com.campus.health.mapper.HospitalMapper;
import com.campus.health.mapper.StudentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 关联名称查询：避免各业务模块重复写联表 SQL
 */
@Service
@RequiredArgsConstructor
public class UserLookupService {

    private final StudentMapper studentMapper;
    private final DoctorMapper doctorMapper;
    private final HospitalMapper hospitalMapper;
    private final CheckupTypeMapper checkupTypeMapper;

    public Map<Long, Student> studentMap(Collection<Long> ids) {
        List<Long> list = clean(ids);
        if (list.isEmpty()) {
            return Collections.emptyMap();
        }
        return studentMapper.selectBatchIds(list).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity(), (a, b) -> a));
    }

    public Map<Long, Doctor> doctorMap(Collection<Long> ids) {
        List<Long> list = clean(ids);
        if (list.isEmpty()) {
            return Collections.emptyMap();
        }
        return doctorMapper.selectBatchIds(list).stream()
                .collect(Collectors.toMap(Doctor::getId, Function.identity(), (a, b) -> a));
    }

    public Map<Long, String> hospitalNameMap(Collection<Long> ids) {
        List<Long> list = clean(ids);
        if (list.isEmpty()) {
            return Collections.emptyMap();
        }
        return hospitalMapper.selectBatchIds(list).stream()
                .collect(Collectors.toMap(Hospital::getId, Hospital::getName, (a, b) -> a));
    }

    public Map<Long, String> checkupTypeNameMap(Collection<Long> ids) {
        List<Long> list = clean(ids);
        if (list.isEmpty()) {
            return Collections.emptyMap();
        }
        return checkupTypeMapper.selectBatchIds(list).stream()
                .collect(Collectors.toMap(CheckupType::getId, CheckupType::getName, (a, b) -> a));
    }

    /**
     * 按姓名 / 学号关键字检索学生主键，供其它模块做条件过滤
     */
    public List<Long> studentIdsByKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return Collections.emptyList();
        }
        return studentMapper.selectList(Wrappers.<Student>lambdaQuery()
                        .like(Student::getName, keyword)
                        .or()
                        .like(Student::getStudentNo, keyword))
                .stream().map(Student::getId).toList();
    }

    private List<Long> clean(Collection<Long> ids) {
        if (ids == null) {
            return Collections.emptyList();
        }
        return ids.stream().filter(Objects::nonNull).distinct().toList();
    }
}
