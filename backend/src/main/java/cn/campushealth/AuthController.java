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
    // 功能模块 · 用户注册与登录功能实现
    @PostMapping(value="/auth/login",consumes="application/json") public Object login(@RequestBody Map<String,Object> body,HttpServletRequest request,HttpServletResponse response){return auth.login(body,request,response);}
    @PostMapping(value="/auth/register",consumes="application/json") public Object register(@RequestBody Map<String,Object> body,HttpServletRequest request,HttpServletResponse response){return auth.register(body,request,response);}
    @GetMapping("/auth/registration-options") public Object registrationOptions(){return map("departments",db.list("SELECT id,name,description FROM hospitals WHERE enabled=TRUE AND service_kind='campus' ORDER BY id"));}
    @GetMapping("/auth/me") public Object me(@RequestAttribute Actor actor,@RequestAttribute String csrfToken){return map("user",actor.view(),"csrfToken",csrfToken);}
    @PostMapping("/auth/logout") public Object logout(@RequestAttribute Actor actor,HttpServletRequest request,HttpServletResponse response){if(actor.role().equals("doctor"))db.update("UPDATE doctor_presence SET is_available=FALSE WHERE doctor_id=?",actor.id());auth.logout(request,response);return Map.of("message","已退出登录。");}
    @PostMapping(value="/auth/password",consumes="application/json") public Object password(@RequestAttribute Actor actor,@RequestBody Map<String,Object> body,HttpServletRequest request,HttpServletResponse response){auth.changePassword(actor,body,request,response);return Map.of("message","密码已修改，请重新登录。");}
}
