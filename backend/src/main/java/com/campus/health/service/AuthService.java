package com.campus.health.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.health.common.BusinessException;
import com.campus.health.common.LoginUser;
import com.campus.health.common.RoleConst;
import com.campus.health.common.UserContext;
import com.campus.health.dto.LoginDTO;
import com.campus.health.dto.LoginLogEntry;
import com.campus.health.dto.PasswordDTO;
import com.campus.health.entity.Admin;
import com.campus.health.entity.Doctor;
import com.campus.health.entity.Student;
import com.campus.health.mapper.AdminMapper;
import com.campus.health.mapper.DoctorMapper;
import com.campus.health.mapper.StudentMapper;
import com.campus.health.util.JwtUtil;
import com.campus.health.vo.LoginVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 登录鉴权
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AdminMapper adminMapper;
    private final StudentMapper studentMapper;
    private final DoctorMapper doctorMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final TokenBlacklistService tokenBlacklistService;
    private final LoginLogService loginLogService;

    public LoginVO login(LoginDTO dto) {
        LoginUser user;
        try {
            user = switch (dto.getRole()) {
                case RoleConst.ADMIN -> loginAdmin(dto.getUsername(), dto.getPassword());
                case RoleConst.STUDENT -> loginStudent(dto.getUsername(), dto.getPassword());
                case RoleConst.DOCTOR -> loginDoctor(dto.getUsername(), dto.getPassword());
                default -> throw new BusinessException("登录身份不正确");
            };
        } catch (BusinessException e) {
            recordLoginLog(dto.getUsername(), null, dto.getRole(), "失败：" + e.getMessage());
            throw e;
        }
        String token = jwtUtil.createToken(user);
        recordLoginLog(user.getUsername(), user.getName(), user.getRole(), "成功");
        return new LoginVO(token, user.getId(), user.getUsername(), user.getName(), user.getRole(), user.getAvatar());
    }

    /**
     * 退出登录：把令牌 jti 写入 Redis 黑名单，TTL 取令牌剩余有效期
     */
    public void logout(String token) {
        if (!StringUtils.hasText(token)) {
            return;
        }
        try {
            LoginUser user = jwtUtil.parseToken(token);
            tokenBlacklistService.revoke(user.getTokenId(), jwtUtil.remainingSeconds(token));
        } catch (Exception e) {
            log.debug("退出登录时解析令牌失败，忽略：{}", e.getMessage());
        }
    }

    /** 异步写登录日志（不阻塞登录主流程） */
    private void recordLoginLog(String username, String name, String role, String result) {
        try {
            loginLogService.recordAsync(new LoginLogEntry(
                    LocalDateTime.now().format(TIME_FORMAT), username, name, role, clientIp(), result));
        } catch (Exception e) {
            log.debug("登录日志记录失败：{}", e.getMessage());
        }
    }

    private String clientIp() {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return "-";
        }
        HttpServletRequest request = attrs.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    public Object currentUser() {
        LoginUser user = UserContext.get();
        return switch (user.getRole()) {
            case RoleConst.ADMIN -> adminMapper.selectById(user.getId());
            case RoleConst.STUDENT -> studentMapper.selectById(user.getId());
            case RoleConst.DOCTOR -> doctorMapper.selectById(user.getId());
            default -> throw new BusinessException("登录状态异常");
        };
    }

    public void changePassword(PasswordDTO dto) {
        LoginUser user = UserContext.get();
        String encoded;
        switch (user.getRole()) {
            case RoleConst.ADMIN -> {
                Admin admin = adminMapper.selectById(user.getId());
                check(admin == null, "账号不存在");
                verify(dto.getOldPassword(), admin.getPassword());
                encoded = passwordEncoder.encode(dto.getNewPassword());
                Admin update = new Admin();
                update.setId(admin.getId());
                update.setPassword(encoded);
                adminMapper.updateById(update);
            }
            case RoleConst.STUDENT -> {
                Student student = studentMapper.selectById(user.getId());
                check(student == null, "账号不存在");
                verify(dto.getOldPassword(), student.getPassword());
                encoded = passwordEncoder.encode(dto.getNewPassword());
                Student update = new Student();
                update.setId(student.getId());
                update.setPassword(encoded);
                studentMapper.updateById(update);
            }
            case RoleConst.DOCTOR -> {
                Doctor doctor = doctorMapper.selectById(user.getId());
                check(doctor == null, "账号不存在");
                verify(dto.getOldPassword(), doctor.getPassword());
                encoded = passwordEncoder.encode(dto.getNewPassword());
                Doctor update = new Doctor();
                update.setId(doctor.getId());
                update.setPassword(encoded);
                doctorMapper.updateById(update);
            }
            default -> throw new BusinessException("登录状态异常");
        }
    }

    private void verify(String raw, String encoded) {
        if (encoded == null || !passwordEncoder.matches(raw, encoded)) {
            throw new BusinessException("原密码不正确");
        }
    }

    private void check(boolean condition, String message) {
        if (condition) {
            throw new BusinessException(message);
        }
    }

    private LoginUser loginAdmin(String username, String password) {
        Admin admin = adminMapper.selectOne(Wrappers.<Admin>lambdaQuery().eq(Admin::getUsername, username));
        if (admin == null) {
            throw new BusinessException("账号不存在");
        }
        if (admin.getStatus() != null && admin.getStatus() == 0) {
            throw new BusinessException("该账号已被停用");
        }
        if (!passwordEncoder.matches(password, admin.getPassword())) {
            throw new BusinessException("密码错误");
        }
        return new LoginUser(admin.getId(), admin.getUsername(), admin.getName(), RoleConst.ADMIN, admin.getAvatar());
    }

    private LoginUser loginStudent(String username, String password) {
        Student student = studentMapper.selectOne(Wrappers.<Student>lambdaQuery().eq(Student::getUsername, username));
        if (student == null) {
            throw new BusinessException("账号不存在");
        }
        if (student.getStatus() != null && student.getStatus() == 0) {
            throw new BusinessException("该账号已被停用");
        }
        if (!passwordEncoder.matches(password, student.getPassword())) {
            throw new BusinessException("密码错误");
        }
        return new LoginUser(student.getId(), student.getUsername(), student.getName(), RoleConst.STUDENT, student.getAvatar());
    }

    private LoginUser loginDoctor(String username, String password) {
        Doctor doctor = doctorMapper.selectOne(Wrappers.<Doctor>lambdaQuery().eq(Doctor::getUsername, username));
        if (doctor == null) {
            throw new BusinessException("账号不存在");
        }
        if (doctor.getStatus() != null && doctor.getStatus() == 0) {
            throw new BusinessException("该账号已被停用");
        }
        if (!passwordEncoder.matches(password, doctor.getPassword())) {
            throw new BusinessException("密码错误");
        }
        return new LoginUser(doctor.getId(), doctor.getUsername(), doctor.getName(), RoleConst.DOCTOR, doctor.getAvatar());
    }
}
