package com.campus.health.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.campus.health.common.BusinessException;
import com.campus.health.dto.PageQuery;
import com.campus.health.entity.Admin;
import com.campus.health.mapper.AdminMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 管理员信息管理
 */
@Service
@RequiredArgsConstructor
public class AdminService extends ServiceImpl<AdminMapper, Admin> {

    private final BCryptPasswordEncoder passwordEncoder;

    public Page<Admin> pageQuery(PageQuery query) {
        LambdaQueryWrapper<Admin> wrapper = Wrappers.<Admin>lambdaQuery()
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(Admin::getName, query.getKeyword())
                        .or().like(Admin::getUsername, query.getKeyword()))
                .eq(query.getStatus() != null, Admin::getStatus, query.getStatus())
                .orderByDesc(Admin::getId);
        return page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
    }

    public void saveAdmin(Admin admin) {
        checkUsername(admin.getUsername(), admin.getId());
        if (admin.getId() == null) {
            if (!StringUtils.hasText(admin.getPassword())) {
                admin.setPassword("123456");
            }
            admin.setPassword(passwordEncoder.encode(admin.getPassword()));
            if (admin.getStatus() == null) {
                admin.setStatus(1);
            }
            save(admin);
        } else {
            Admin old = getById(admin.getId());
            if (old == null) {
                throw new BusinessException("管理员不存在");
            }
            // 编辑时不修改密码
            admin.setPassword(null);
            admin.setUsername(old.getUsername());
            updateById(admin);
        }
    }

    public void resetPassword(Long id) {
        Admin admin = getById(id);
        if (admin == null) {
            throw new BusinessException("管理员不存在");
        }
        Admin update = new Admin();
        update.setId(id);
        update.setPassword(passwordEncoder.encode("123456"));
        updateById(update);
    }

    private void checkUsername(String username, Long id) {
        long count = count(Wrappers.<Admin>lambdaQuery()
                .eq(Admin::getUsername, username)
                .ne(id != null, Admin::getId, id));
        if (count > 0) {
            throw new BusinessException("该登录账号已存在");
        }
    }
}
