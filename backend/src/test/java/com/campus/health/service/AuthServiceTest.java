package com.campus.health.service;

import com.campus.health.common.BusinessException;
import com.campus.health.dto.LoginDTO;
import com.campus.health.dto.LoginLogEntry;
import com.campus.health.entity.Admin;
import com.campus.health.entity.Doctor;
import com.campus.health.entity.Student;
import com.campus.health.mapper.AdminMapper;
import com.campus.health.mapper.DoctorMapper;
import com.campus.health.mapper.StudentMapper;
import com.campus.health.util.JwtUtil;
import com.campus.health.vo.LoginVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 登录鉴权单元测试：正常登录、密码错误、账号停用、角色非法、令牌作废
 */
class AuthServiceTest {

    private AdminMapper adminMapper;
    private StudentMapper studentMapper;
    private DoctorMapper doctorMapper;
    private BCryptPasswordEncoder passwordEncoder;
    private JwtUtil jwtUtil;
    private TokenBlacklistService tokenBlacklistService;
    private LoginLogService loginLogService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        adminMapper = mock(AdminMapper.class);
        studentMapper = mock(StudentMapper.class);
        doctorMapper = mock(DoctorMapper.class);
        passwordEncoder = mock(BCryptPasswordEncoder.class);
        jwtUtil = mock(JwtUtil.class);
        tokenBlacklistService = mock(TokenBlacklistService.class);
        loginLogService = mock(LoginLogService.class);
        authService = new AuthService(adminMapper, studentMapper, doctorMapper,
                passwordEncoder, jwtUtil, tokenBlacklistService, loginLogService);
    }

    private LoginDTO dto(String role, String username, String password) {
        LoginDTO dto = new LoginDTO();
        dto.setRole(role);
        dto.setUsername(username);
        dto.setPassword(password);
        return dto;
    }

    private Admin admin(int status, String encoded) {
        Admin admin = new Admin();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setName("王主任");
        admin.setPassword(encoded);
        admin.setStatus(status);
        return admin;
    }

    @Test
    @DisplayName("管理员登录成功：返回令牌并异步记录登录日志")
    void loginSuccess() {
        when(adminMapper.selectOne(any())).thenReturn(admin(1, "encoded"));
        when(passwordEncoder.matches("123456", "encoded")).thenReturn(true);
        when(jwtUtil.createToken(any())).thenReturn("jwt-token");

        LoginVO vo = authService.login(dto("ADMIN", "admin", "123456"));

        assertThat(vo.getToken()).isEqualTo("jwt-token");
        assertThat(vo.getRole()).isEqualTo("ADMIN");
        assertThat(vo.getName()).isEqualTo("王主任");

        ArgumentCaptor<LoginLogEntry> captor = ArgumentCaptor.forClass(LoginLogEntry.class);
        verify(loginLogService).recordAsync(captor.capture());
        assertThat(captor.getValue().getResult()).isEqualTo("成功");
        assertThat(captor.getValue().getUsername()).isEqualTo("admin");
    }

    @Test
    @DisplayName("密码错误时拒绝登录并记录失败日志")
    void wrongPassword() {
        when(adminMapper.selectOne(any())).thenReturn(admin(1, "encoded"));
        when(passwordEncoder.matches("bad", "encoded")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(dto("ADMIN", "admin", "bad")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("密码错误");

        ArgumentCaptor<LoginLogEntry> captor = ArgumentCaptor.forClass(LoginLogEntry.class);
        verify(loginLogService).recordAsync(captor.capture());
        assertThat(captor.getValue().getResult()).startsWith("失败");
    }

    @Test
    @DisplayName("账号停用后无法登录")
    void disabledAccount() {
        when(adminMapper.selectOne(any())).thenReturn(admin(0, "encoded"));

        assertThatThrownBy(() -> authService.login(dto("ADMIN", "admin", "123456")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("停用");
    }

    @Test
    @DisplayName("账号不存在")
    void accountNotFound() {
        when(studentMapper.selectOne(any())).thenReturn(null);

        assertThatThrownBy(() -> authService.login(dto("STUDENT", "2021009", "123456")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("账号不存在");
    }

    @Test
    @DisplayName("非法登录身份被拒绝")
    void invalidRole() {
        assertThatThrownBy(() -> authService.login(dto("GUEST", "admin", "123456")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("登录身份不正确");
    }

    @Test
    @DisplayName("学生与医生登录分别走各自账号表")
    void studentAndDoctorLogin() {
        Student student = new Student();
        student.setId(5L);
        student.setUsername("2021001");
        student.setName("刘洋");
        student.setPassword("encoded");
        student.setStatus(1);
        when(studentMapper.selectOne(any())).thenReturn(student);

        Doctor doctor = new Doctor();
        doctor.setId(7L);
        doctor.setUsername("doctor01");
        doctor.setName("李医生");
        doctor.setPassword("encoded");
        doctor.setStatus(1);
        when(doctorMapper.selectOne(any())).thenReturn(doctor);

        when(passwordEncoder.matches(any(), any())).thenReturn(true);
        when(jwtUtil.createToken(any())).thenReturn("token");

        assertThat(authService.login(dto("STUDENT", "2021001", "123456")).getRole()).isEqualTo("STUDENT");
        assertThat(authService.login(dto("DOCTOR", "doctor01", "123456")).getRole()).isEqualTo("DOCTOR");
    }

    @Test
    @DisplayName("退出登录：解析出的 jti 被写入黑名单，TTL 取剩余有效期")
    void logoutWritesBlacklist() {
        com.campus.health.common.LoginUser user = new com.campus.health.common.LoginUser(1L, "admin", "王主任", "ADMIN", null);
        user.setTokenId("jti-123");
        when(jwtUtil.parseToken("token")).thenReturn(user);
        when(jwtUtil.remainingSeconds("token")).thenReturn(3600L);

        authService.logout("token");

        verify(tokenBlacklistService).revoke("jti-123", 3600L);
    }

    @Test
    @DisplayName("退出登录时令牌非法不抛异常（幂等）")
    void logoutWithBadToken() {
        when(jwtUtil.parseToken("bad")).thenThrow(new IllegalArgumentException("bad token"));

        authService.logout("bad");
        authService.logout("");
        authService.logout(null);

        verify(tokenBlacklistService, org.mockito.Mockito.never()).revoke(any(), anyLong());
    }
}
