package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.BusinessException;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.Doctor;
import com.campus.health.mapper.DoctorMapper;
import com.campus.health.vo.DoctorVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

/**
 * 医生信息管理
 */
@Service
@RequiredArgsConstructor
public class DoctorService extends ServiceImpl<DoctorMapper, Doctor> {

    private final BCryptPasswordEncoder passwordEncoder;
    private final UserLookupService lookupService;

    public Page<DoctorVO> pageQuery(PageQuery query) {
        LambdaQueryWrapper<Doctor> wrapper = Wrappers.<Doctor>lambdaQuery()
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(Doctor::getName, query.getKeyword())
                        .or().like(Doctor::getUsername, query.getKeyword())
                        .or().like(Doctor::getDepartment, query.getKeyword()))
                .eq(query.getStatus() != null, Doctor::getStatus, query.getStatus())
                .orderByDesc(Doctor::getId);
        Page<Doctor> source = page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        Page<DoctorVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(toVOList(source.getRecords()));
        return result;
    }

    public DoctorVO detail(Long id) {
        Doctor doctor = getById(id);
        if (doctor == null) {
            throw new BusinessException("医生不存在");
        }
        return toVOList(List.of(doctor)).get(0);
    }

    /** 供学生选择问诊医生 */
    public List<DoctorVO> listAvailable() {
        return toVOList(list(Wrappers.<Doctor>lambdaQuery()
                .eq(Doctor::getStatus, 1)
                .orderByAsc(Doctor::getId)));
    }

    public void saveDoctor(Doctor doctor) {
        long count = count(Wrappers.<Doctor>lambdaQuery()
                .eq(Doctor::getUsername, doctor.getUsername())
                .ne(doctor.getId() != null, Doctor::getId, doctor.getId()));
        if (count > 0) {
            throw new BusinessException("该登录账号已存在");
        }
        if (doctor.getId() == null) {
            if (!StringUtils.hasText(doctor.getPassword())) {
                doctor.setPassword("123456");
            }
            doctor.setPassword(passwordEncoder.encode(doctor.getPassword()));
            if (doctor.getStatus() == null) {
                doctor.setStatus(1);
            }
            save(doctor);
        } else {
            doctor.setPassword(null);
            updateById(doctor);
        }
    }

    public void resetPassword(Long id) {
        Doctor doctor = getById(id);
        if (doctor == null) {
            throw new BusinessException("医生不存在");
        }
        Doctor update = new Doctor();
        update.setId(id);
        update.setPassword(passwordEncoder.encode("123456"));
        updateById(update);
    }

    private List<DoctorVO> toVOList(List<Doctor> doctors) {
        Map<Long, String> hospitalNames = lookupService.hospitalNameMap(
                doctors.stream().map(Doctor::getHospitalId).toList());
        return doctors.stream().map(doctor -> {
            DoctorVO vo = new DoctorVO();
            org.springframework.beans.BeanUtils.copyProperties(doctor, vo);
            vo.setHospitalName(hospitalNames.get(doctor.getHospitalId()));
            return vo;
        }).toList();
    }
}
