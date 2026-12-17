package com.campus.health.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理：统一返回 Result，并同步设置语义化的 HTTP 状态码
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private ResponseEntity<Result<Void>> build(HttpStatus status, Integer code, String message) {
        return ResponseEntity.status(status).body(Result.fail(code, message));
    }

    /** 业务异常：由 Service 主动抛出 */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusiness(BusinessException e) {
        Integer code = e.getCode() == null ? 400 : e.getCode();
        HttpStatus status = switch (code) {
            case 401 -> HttpStatus.UNAUTHORIZED;
            case 403 -> HttpStatus.FORBIDDEN;
            case 404 -> HttpStatus.NOT_FOUND;
            case 500 -> HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.BAD_REQUEST;
        };
        log.warn("业务异常[{}]: {}", code, e.getMessage());
        return build(status, code, e.getMessage());
    }

    /** 参数校验失败（@Valid） */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<Result<Void>> handleValid(Exception e) {
        FieldError error = null;
        if (e instanceof MethodArgumentNotValidException ex) {
            error = ex.getBindingResult().getFieldError();
        } else if (e instanceof BindException ex) {
            error = ex.getBindingResult().getFieldError();
        }
        String message = error == null ? "参数校验失败" : error.getDefaultMessage();
        return build(HttpStatus.BAD_REQUEST, 400, message);
    }

    /** 请求体不是合法 JSON、字段类型不匹配 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败: {}", e.getMessage());
        return build(HttpStatus.BAD_REQUEST, 400, "请求参数格式错误，请检查字段类型与 JSON 结构");
    }

    /** 路径参数/查询参数类型错误、缺少必填参数 */
    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<Result<Void>> handleParam(Exception e) {
        log.warn("参数类型错误: {}", e.getMessage());
        return build(HttpStatus.BAD_REQUEST, 400, "请求参数类型错误或缺少必填参数");
    }

    /** 请求方法不支持 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMethod(HttpRequestMethodNotSupportedException e) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, 405, "请求方式不支持：" + e.getMethod());
    }

    /** 访问不存在的接口 */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<Result<Void>> handleNotFound(Exception e) {
        return build(HttpStatus.NOT_FOUND, 404, "接口不存在，请检查请求地址");
    }

    /** 上传文件超过大小限制 */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> handleUploadSize(MaxUploadSizeExceededException e) {
        log.warn("上传文件过大: {}", e.getMessage());
        return build(HttpStatus.PAYLOAD_TOO_LARGE, 413, "上传文件超过大小限制（单个文件最大 20MB）");
    }

    /** 数据库异常：多为 MySQL 未启动或账号密码错误 */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Result<Void>> handleDataAccess(DataAccessException e) {
        log.error("数据库访问异常", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, 500,
                "数据库访问失败，请检查 MySQL 是否已启动，以及连接配置是否正确");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleOther(Exception e) {
        log.error("系统异常", e);
        String message = e.getMessage() == null ? "系统繁忙，请稍后再试" : "系统繁忙，请稍后再试：" + e.getMessage();
        return build(HttpStatus.INTERNAL_SERVER_ERROR, 500, message);
    }
}
