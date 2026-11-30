package cn.campushealth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import org.springframework.context.annotation.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private static final Logger log=LoggerFactory.getLogger(WebConfig.class);
    private final AuthService auth;
    public WebConfig(AuthService auth){this.auth=auth;}
    @Override public void addInterceptors(InterceptorRegistry registry){registry.addInterceptor(new HandlerInterceptor(){
        @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler){
            response.setHeader("Cache-Control","no-store");response.setHeader("X-Content-Type-Options","nosniff");
            boolean write=!java.util.Set.of("GET","HEAD","OPTIONS").contains(request.getMethod());
            if(write&&!RequestOrigins.allowed(request.getHeader("Origin"),request.getScheme(),request.getHeader("Host"))){log.warn("Rejected request origin for host {}",request.getHeader("Host"));throw new ApiException(403,"请求来源不受信任，请从一键启动打开的地址访问系统。");}
            if(request.getRequestURI().equals("/api/health")||request.getRequestURI().equals("/api/auth/login"))return true;
            Map<String,Object> session=auth.session(request);Actor actor=Actor.from(session);request.setAttribute("actor",actor);request.setAttribute("csrfToken",session.get("csrf_token"));
            if(write&&actor.mustChangePassword()&&!request.getRequestURI().equals("/api/auth/password")&&!request.getRequestURI().equals("/api/auth/logout"))throw new ApiException(403,"首次登录请先修改初始密码。");
            if(write){String sent=request.getHeader("X-CSRF-Token"),expected=Database.str(session,"csrf_token");if(sent==null||!MessageDigest.isEqual(sent.getBytes(StandardCharsets.UTF_8),expected.getBytes(StandardCharsets.UTF_8)))throw new ApiException(403,"安全校验失败，请刷新后重试。");}
            return true;
        }
    }).addPathPatterns("/api/**");}
}
