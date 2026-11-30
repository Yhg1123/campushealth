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

@Service
public class AuthService {
    public static final String COOKIE="campus_health_session";
    private final Database db;
    private final UserMapper users;
    final BCryptPasswordEncoder passwords=new BCryptPasswordEncoder(11);
    final SecureRandom random=new SecureRandom();
    final Map<String,Attempt> attempts=new ConcurrentHashMap<>();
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
    public Map<String,Object> login(Map<String,Object> values,HttpServletRequest request,HttpServletResponse response){
        String username=text(values,"username",64),password=text(values,"password",128),bucket=request.getRemoteAddr()+":"+username;
        long now=System.currentTimeMillis();Attempt attempt=attempts.get(bucket);
        if(attempt!=null&&now-attempt.since<60_000&&attempt.count>=8)throw new ApiException(429,"登录尝试过多，请一分钟后重试。");
        if(attempts.size()>10000)attempts.entrySet().removeIf(e->now-e.getValue().since>60_000);
        var user=users.findByUsername(username);
        String fallback="$2a$11$yqGgG47MkiHcG6I1GZTJnu/C/mrS3JW3YhS9Si6a8AcjPZXi3Gg6a";
        boolean valid=passwords.matches(password,user==null?fallback:str(user,"password_hash"));
        if(!valid||user==null||!bool(user.get("enabled"))){attempts.compute(bucket,(k,a)->a==null||now-a.since>60_000?new Attempt(1,now):new Attempt(a.count+1,a.since));throw new ApiException(401,"账号、密码不正确或账号已停用。");}
        String expected=str(values,"role");if(!expected.isEmpty()&&!expected.equals(str(user,"role")))throw new ApiException(401,"账号与所选身份不匹配。");
        attempts.remove(bucket);String token=token(),csrf=token();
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
    public void audit(Actor actor,String action,String target){db.insert("operation_logs",map("actor_id",actor==null?null:actor.id(),"operator_name",actor==null?"系统初始化":actor.name(),"action",action,"target",target,"result","成功","occurred_at",now()));}
}
