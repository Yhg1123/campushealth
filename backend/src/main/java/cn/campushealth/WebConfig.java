// 【后端】【账号权限】在请求进入控制器前处理身份与请求校验，将当前用户传给业务层。
package cn.campushealth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// 【后端】功能模块 · 多角色权限控制功能开发
@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final AuthService auth;
    public WebConfig(AuthService auth){this.auth=auth;}
    @Override public void addInterceptors(InterceptorRegistry registry){registry.addInterceptor(new HandlerInterceptor(){
        // 【后端】检查入口 · 权限问题修复与系统配置检查
        @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler){
            response.setHeader("Cache-Control","no-store");response.setHeader("X-Content-Type-Options","nosniff");
            boolean write=!java.util.Set.of("GET","HEAD","OPTIONS").contains(request.getMethod());
            if(java.util.Set.of("/api/health","/api/auth/login","/api/auth/register").contains(request.getRequestURI()))return true;
            if(java.util.Set.of("GET","HEAD").contains(request.getMethod()) &&
                (request.getRequestURI().equals("/api/login-banners") ||
                 request.getRequestURI().matches("/api/login-banners/images/PI[a-f0-9]{24}")))return true;
            Map<String,Object> session=auth.session(request);Actor actor=Actor.from(session);request.setAttribute("actor",actor);request.setAttribute("csrfToken",session.get("csrf_token"));
            if(write&&actor.mustChangePassword()&&!request.getRequestURI().equals("/api/auth/password")&&!request.getRequestURI().equals("/api/auth/logout"))throw new ApiException(403,"首次登录请先修改初始密码。");
            if(write){String sent=request.getHeader("X-CSRF-Token"),expected=Database.str(session,"csrf_token");if(sent==null||!MessageDigest.isEqual(sent.getBytes(StandardCharsets.UTF_8),expected.getBytes(StandardCharsets.UTF_8)))throw new ApiException(403,"安全校验失败，请刷新后重试。");}
            return true;
        }
    }).addPathPatterns("/api/**");}
}
