package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.BusinessException;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.Student;
import com.campus.health.mapper.StudentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 高校学生信息管理
 */
@Service
@RequiredArgsConstructor
public class StudentService extends ServiceImpl<StudentMapper, Student> {

    private final BCryptPasswordEncoder passwordEncoder;

    public Page<Student> pageQuery(PageQuery query) {
        LambdaQueryWrapper<Student> wrapper = Wrappers.<Student>lambdaQuery()
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(Student::getName, query.getKeyword())
                        .or().like(Student::getStudentNo, query.getKeyword())
                        .or().like(Student::getPhone, query.getKeyword()))
                .eq(query.getStatus() != null, Student::getStatus, query.getStatus())
                .orderByDesc(Student::getId);
        return page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
    }

    public void saveStudent(Student student) {
        if (!StringUtils.hasText(student.getUsername())) {
            throw new BusinessException("请填写登录账号");
        }
        if (!StringUtils.hasText(student.getStudentNo())) {
            throw new BusinessException("请填写学号");
        }
        if (!StringUtils.hasText(student.getName())) {
            throw new BusinessException("请填写学生姓名");
        }
        if (StringUtils.hasText(student.getPhone()) && !student.getPhone().matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException("手机号格式不正确");
        }
        checkUnique(student);
        if (student.getId() == null) {
            if (!StringUtils.hasText(student.getPassword())) {
                student.setPassword("123456");
            }
            student.setPassword(passwordEncoder.encode(student.getPassword()));
            if (student.getStatus() == null) {
                student.setStatus(1);
            }
            save(student);
        } else {
            Student old = getById(student.getId());
            if (old == null) {
                throw new BusinessException("学生信息不存在");
            }
            student.setPassword(null);
            updateById(student);
        }
    }

    public void resetPassword(Long id) {
        Student student = getById(id);
        if (student == null) {
            throw new BusinessException("学生信息不存在");
        }
        Student update = new Student();
        update.setId(id);
        update.setPassword(passwordEncoder.encode("123456"));
        updateById(update);
    }

    /** 学生本人完善资料 */
    public void updateProfile(Student student) {
        if (student.getId() == null) {
            throw new BusinessException("缺少学生主键");
        }
        student.setPassword(null);
        student.setUsername(null);
        student.setStudentNo(null);
        student.setStatus(null);
        updateById(student);
    }

    public Student getByUsername(String username) {
        return getOne(Wrappers.<Student>lambdaQuery().eq(Student::getUsername, username), false);
    }

    private void checkUnique(Student student) {
        long count = count(Wrappers.<Student>lambdaQuery()
                .eq(Student::getUsername, student.getUsername())
                .ne(student.getId() != null, Student::getId, student.getId()));
        if (count > 0) {
            throw new BusinessException("该登录账号已存在");
        }
        if (StringUtils.hasText(student.getStudentNo())) {
            long noCount = count(Wrappers.<Student>lambdaQuery()
                    .eq(Student::getStudentNo, student.getStudentNo())
                    .ne(student.getId() != null, Student::getId, student.getId()));
            if (noCount > 0) {
                throw new BusinessException("该学号已存在");
            }
        }
    }
}
