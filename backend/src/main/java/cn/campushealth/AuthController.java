// 【后端】【账号权限】登录、注册、当前身份、退出和修改密码的 HTTP 入口。
package cn.campushealth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.web.bind.annotation.*;
import static cn.campushealth.Database.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    final AuthService auth;final Database db;final ApplicationAvailability availability;
    @Value("${campus.instance}") String instance;
    @Value("${campus.project-id}") String projectId;
    public AuthController(AuthService auth,Database db,ApplicationAvailability availability){this.auth=auth;this.db=db;this.availability=availability;}
    @GetMapping("/health") public Object health(){if(availability.getReadinessState()!=ReadinessState.ACCEPTING_TRAFFIC||db.count("SELECT COUNT(*) FROM sys_users")==0)throw new ApiException(503,"数据库与服务目录正在初始化。");return map("status","UP","database","MySQL","date",today().toString(),"service","campus-health-api","projectId",projectId,"instanceId",instance,"pid",ProcessHandle.current().pid());}
    // 【后端】功能模块 · 用户注册与登录功能实现
    // 【后端】 【登录】凭账号和密码创建服务端会话。
    @PostMapping(value="/auth/login",consumes="application/json") public Object login(@RequestBody Map<String,Object> body,HttpServletRequest request,HttpServletResponse response){return auth.login(body,request,response);}
    // 【后端】 【注册】学生自助注册的请求入口。
    @PostMapping(value="/auth/register",consumes="application/json") public Object register(@RequestBody Map<String,Object> body,HttpServletRequest request,HttpServletResponse response){return auth.register(body,request,response);}
    // 【后端】 【账号权限】返回当前会话身份，供页面刷新时恢复工作台。
    @GetMapping("/auth/me") public Object me(@RequestAttribute Actor actor,@RequestAttribute String csrfToken){return map("user",actor.view(),"csrfToken",csrfToken);}
    // 【后端】 【退出登录】注销当前会话并清除浏览器登录凭据。
    @PostMapping("/auth/logout") public Object logout(@RequestAttribute Actor actor,HttpServletRequest request,HttpServletResponse response){
        // 退出清除在线心跳，保留本班手动暂离的选择。签到记录由签退或时段到期结束。
        if(actor.role().equals("doctor"))db.update("DELETE FROM doctor_presence WHERE doctor_id=? AND is_available=TRUE",actor.id());
        auth.logout(request,response);return Map.of("message","已退出登录。");
    }
    // 【后端】 【修改密码】当前用户确认原密码并设置新密码。
    @PostMapping(value="/auth/password",consumes="application/json") public Object password(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body,HttpServletRequest request,HttpServletResponse response){auth.changePassword(actor,body,request,response);return Map.of("message","密码已修改，请重新登录。");}
}
