package cn.campushealth;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiErrors {
    private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);
    @ExceptionHandler(LoginGuard.Throttled.class)
    ResponseEntity<?> throttled(LoginGuard.Throttled e) {
        return ResponseEntity.status(429).header("Retry-After", Long.toString(e.seconds))
                .body(Map.of("code", 429, "message", e.getMessage(), "retryAfter", e.seconds));
    }
    @ExceptionHandler(ApiException.class)
    ResponseEntity<?> business(ApiException e) { return error(e.status, e.getMessage()); }
    @ExceptionHandler({DataIntegrityViolationException.class, ConcurrencyFailureException.class})
    ResponseEntity<?> conflict(Exception e) { return error(409, "数据已变更、编号重复或关联约束不满足，请刷新后重试。"); }
    @ExceptionHandler({DataAccessResourceFailureException.class,CannotCreateTransactionException.class})
    ResponseEntity<?> unavailable(Exception e) { return error(503, "数据库连接暂时不可用，请稍后重试或使用一键启动重新连接。"); }
    @ExceptionHandler({HttpMessageNotReadableException.class, IllegalArgumentException.class})
    ResponseEntity<?> invalid(Exception e) { return error(400, "请求内容或日期格式不正确。"); }
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    ResponseEntity<?> uploadSize(Exception e) { return error(413, "上传图片过大，请选择不超过4MB的JPG或PNG。"); }
    @ExceptionHandler(Exception.class)
    ResponseEntity<?> unexpected(Exception e) { log.error("Request failed: {}", e.getClass().getName()); return error(500, "服务暂时不可用，请查看服务日志。"); }
    static ResponseEntity<?> error(int code, String message) { return ResponseEntity.status(code).body(Map.of("code", code, "message", message)); }
}
