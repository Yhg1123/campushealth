package cn.campushealth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import static cn.campushealth.Database.*;

// 功能模块 · 用户认证模块基础开发
@Service
public class AuthService {
    public static final String COOKIE="campus_health_session";
    private final Database db;
    private final UserMapper users;
    final BCryptPasswordEncoder passwords=new BCryptPasswordEncoder(11);
    final SecureRandom random=new SecureRandom();
    final Map<String,Attempt> attempts=new ConcurrentHashMap<>();
    final Map<String,Attempt> registrations=new ConcurrentHashMap<>();
    @Value("${campus.cookie-secure:false}") boolean secure;
    record Attempt(int count, long since){}
    public AuthService(Database db,UserMapper users){this.db=db;this.users=users;}
    public String hashPassword(String value){return passwords.encode(value);}
    public String token(){byte[] bytes=new byte[32];random.nextBytes(bytes);return HexFormat.of().formatHex(bytes);}
    static String hash(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    public String cookie(HttpServletRequest request){if(request.getCookies()!=null)for(var cookie:request.getCookies())if(COOKIE.equals(cookie.getName()))return cookie.getValue();return "";}
    public Map<String,Object> session(HttpServletRequest request){String token=cookie(request);if(token.length()!=64)throw new ApiException(401,"请先登录。");var s=db.optional("SELECT u.*,s.csrf_token,s.token_hash FROM auth_sessions s JOIN sys_users u ON u.id=s.user_id WHERE s.token_hash=? AND s.expires_at>CURRENT_TIMESTAMP AND u.enabled=TRUE",hash(token));if(s==null)throw new ApiException(401,"登录已过期或账号已停用，请重新登录。");return s;}
    void setCookie(HttpServletResponse response,String token,Duration age){response.addHeader(HttpHeaders.SET_COOKIE,ResponseCookie.from(COOKIE,token).httpOnly(true).secure(secure).sameSite("Strict").path("/api").maxAge(age).build().toString());}
    @Transactional
    public Map<String,Object> register(Map<String,Object> values,HttpServletRequest request,HttpServletResponse response){
        long now=System.currentTimeMillis();String address=request.getRemoteAddr();
        if(registrations.size()>10000)registrations.entrySet().removeIf(e->now-e.getValue().since>600_000);
        Attempt attempt=registrations.compute(address,(key,prior)->prior==null||now-prior.since>600_000?new Attempt(1,now):new Attempt(prior.count+1,prior.since));
        if(attempt.count>20)throw new ApiException(429,"注册尝试过于频繁，请稍后再试。");
        String role=str(values,"role");if(role.isEmpty())role="student";ApiException.require(Set.of("student","doctor","admin").contains(role),"注册身份无效。");
        String name=text(values,"name",80),phone=text(values,"phone",40),username=text(values,"username",64),department=text(values,"department",160),password=text(values,"password",72),confirmation=text(values,"confirmPassword",72);
        ApiException.require(phone.matches("[0-9+*\\-\\s]{7,20}")&&phone.chars().filter(Character::isDigit).count()>=7,"请输入有效联系电话（至少7位数字）。");
        ApiException.require(username.matches("[A-Za-z0-9][A-Za-z0-9_.@-]{3,63}"),"账号需为 4–64 位字母、数字或 . _ @ -，并以字母或数字开头。");
        passwordPolicy(password);ApiException.require(password.equals(confirmation),"两次输入的密码不一致。");
        if(users.findByUsername(username)!=null)throw new ApiException(409,"该账号已存在，请直接登录或更换账号。");
        boolean automatic=role.equals("student");String hospital=null;if(role.equals("doctor")){hospital=text(values,"hospitalId",48);ApiException.require(db.count("SELECT COUNT(*) FROM hospitals WHERE id=? AND enabled=TRUE AND service_kind='campus'",hospital)==1,"请选择校医院的有效科室。");department=str(db.one("SELECT name FROM hospitals WHERE id=?",hospital),"name");}
        String id=id(automatic?"S":"RG");
        db.insert("sys_users",map("id",id,"username",username,"password_hash",hashPassword(password),"role",role,"name",name,"department",department,"phone",phone,"hospital_id",hospital,"enabled",automatic,"must_change_password",false,"registration_status",automatic?"approved":"pending","registration_requested_at",now()));
        if(automatic)db.insert("student_profiles",map("user_id",id));
        var user=db.one("SELECT * FROM sys_users WHERE id=?",id);
        audit(Actor.from(user),automatic?"注册学生账号":"提交账号注册申请",id);if(!automatic)return map("pendingApproval",true,"message","申请已提交，管理员审核通过后可登录。","username",username,"role",role);
        attempts.remove(address+":"+username);
        return createSession(user,request,response);
    }
    @Transactional
    public Map<String,Object> login(Map<String,Object> values,HttpServletRequest request,HttpServletResponse response){
        String username=text(values,"username",64),password=text(values,"password",128),bucket=request.getRemoteAddr()+":"+username;
        long now=System.currentTimeMillis();Attempt attempt=attempts.get(bucket);
        if(attempt!=null&&now-attempt.since<60_000&&attempt.count>=8)throw new ApiException(429,"登录尝试过多，请一分钟后重试。");
        if(attempts.size()>10000)attempts.entrySet().removeIf(e->now-e.getValue().since>60_000);
        var user=users.findByUsername(username);
        String fallback="$2a$11$yqGgG47MkiHcG6I1GZTJnu/C/mrS3JW3YhS9Si6a8AcjPZXi3Gg6a";
        boolean valid=passwords.matches(password,user==null?fallback:str(user,"password_hash"));
        if(valid&&user!=null&&!bool(user.get("enabled"))&&Set.of("pending","rejected").contains(str(user,"registration_status")))throw new ApiException(403,str(user,"registration_status").equals("pending")?"注册申请正在等待管理员审核。":"注册申请未通过，请联系管理员了解原因。");
        if(!valid||user==null||!bool(user.get("enabled"))){attempts.compute(bucket,(k,a)->a==null||now-a.since>60_000?new Attempt(1,now):new Attempt(a.count+1,a.since));throw new ApiException(401,"账号、密码不正确或账号已停用。");}
        // Identity always comes from the verified database account, never from a caller-selected role.
        attempts.remove(bucket);return createSession(user,request,response);
    }
    private Map<String,Object> createSession(Map<String,Object> user,HttpServletRequest request,HttpServletResponse response){
        String token=token(),csrf=token();
        String previous=cookie(request);if(previous.length()==64)db.update("DELETE FROM auth_sessions WHERE token_hash=?",hash(previous));
        db.insert("auth_sessions",map("token_hash",hash(token),"user_id",user.get("id"),"csrf_token",csrf,"expires_at",java.sql.Timestamp.from(Instant.now().plus(Duration.ofHours(8))),"created_at",now()));
        setCookie(response,token,Duration.ofHours(8));Actor actor=Actor.from(user);audit(actor,"登录系统",actor.id());return map("user",actor.view(),"csrfToken",csrf);
    }
    public void logout(HttpServletRequest request,HttpServletResponse response){String token=cookie(request);if(token.length()==64)db.update("DELETE FROM auth_sessions WHERE token_hash=?",hash(token));setCookie(response,"",Duration.ZERO);}
    @Transactional
    public void changePassword(Actor actor,Map<String,Object> values,HttpServletRequest request,HttpServletResponse response){
        String old=text(values,"currentPassword",128),next=text(values,"newPassword",128);passwordPolicy(next);
        var user=db.one("SELECT * FROM sys_users WHERE id=? FOR UPDATE",actor.id());
        ApiException.require(passwords.matches(old,str(user,"password_hash")),"当前密码不正确。");ApiException.require(!old.equals(next),"新密码不能与当前密码相同。");
        db.update("UPDATE sys_users SET password_hash=?,must_change_password=FALSE,version=version+1 WHERE id=?",passwords.encode(next),actor.id());
        db.update("DELETE FROM auth_sessions WHERE user_id=?",actor.id());setCookie(response,"",Duration.ZERO);audit(actor,"修改密码",actor.id());
    }
    public void passwordPolicy(String value){ApiException.require(value.length()>=10&&value.length()<=72&&value.chars().anyMatch(Character::isLetter)&&value.chars().anyMatch(Character::isDigit),"密码需为 10–72 位，且同时包含字母和数字。");}
    @Scheduled(fixedDelay=300000,initialDelay=300000)
    public void purgeExpiredSessions(){db.update("DELETE FROM auth_sessions WHERE expires_at<CURRENT_TIMESTAMP LIMIT 1000");}
    // 功能模块 · 系统管理与操作日志功能完善
    public void audit(Actor actor,String action,String target){db.insert("operation_logs",map("actor_id",actor==null?null:actor.id(),"operator_name",actor==null?"系统初始化":actor.name(),"action",action,"target",target,"result","成功","occurred_at",now()));}
}
