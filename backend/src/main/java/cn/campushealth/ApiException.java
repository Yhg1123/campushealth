// 【后端】【接口异常】由服务层携带状态码和业务提示抛出，交给 ApiErrors 统一响应。
package cn.campushealth;

public class ApiException extends RuntimeException {
    public final int status;
    public ApiException(int status, String message) { super(message); this.status = status; }
    public static void require(boolean condition, String message) { if (!condition) throw new ApiException(400, message); }
    public static void conflict(boolean condition, String message) { if (!condition) throw new ApiException(409, message); }
}
