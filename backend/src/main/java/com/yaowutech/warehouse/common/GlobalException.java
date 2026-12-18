package com.yaowutech.warehouse.common;

import com.yaowutech.helix.sdk.useraccess.common.UserAccessException;
import com.yaowutech.helix.sdk.useraccess.common.UserAccessResponse;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import tools.jackson.databind.ObjectMapper;

/**
 * 唯一中文错误处理入口，Security 过滤器复用相同响应格式。
 * @author warehouse
 * @since 2026-12-11
 */
@Slf4j
@RestControllerAdvice
@Order(0)
@RequiredArgsConstructor
public class GlobalException {
    private final ObjectMapper json;

    /** 返回已知中文业务错误。 */
    @ExceptionHandler(ErrorEnum.ErrorException.class)
    public ResponseEntity<ApiResponse<Void>> business(ErrorEnum.ErrorException error) {
        return ResponseEntity.status(error.getError().getStatus()).body(ApiResponse.failure(error));
    }

    /** 在统一出口处理用户权限 SDK 的业务错误。 */
    @ExceptionHandler(UserAccessException.class)
    public ResponseEntity<UserAccessResponse<Void>> userAccess(UserAccessException error) {
        return ResponseEntity.status(error.getError().getHttpStatus()).body(UserAccessResponse.failure(error));
    }

    /** 字段校验与非法请求不泄露内部属性；GET 查询参数绑定失败同样走这里。 */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class,
            ConstraintViolationException.class, HttpMessageNotReadableException.class,
            HandlerMethodValidationException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponse<Void>> validation(Exception error) {
        return ResponseEntity.status(ErrorEnum.INVALID_ARGUMENT.getStatus())
                .body(ApiResponse.failure(ErrorEnum.INVALID_ARGUMENT));
    }

    /** 对并发触发的唯一索引冲突给出稳定响应。 */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ApiResponse<Void>> duplicate(DuplicateKeyException error) {
        return ResponseEntity.status(ErrorEnum.DUPLICATE_RECORD.getStatus())
                .body(ApiResponse.failure(ErrorEnum.DUPLICATE_RECORD));
    }

    /** 方法权限拒绝保持 403，不触发前端登出。 */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> forbidden(AccessDeniedException error) {
        return ResponseEntity.status(ErrorEnum.ACCESS_DENIED.getStatus())
                .body(ApiResponse.failure(ErrorEnum.ACCESS_DENIED));
    }

    /** 请求超时不伪装成成功。 */
    @ExceptionHandler(AsyncRequestTimeoutException.class)
    public ResponseEntity<ApiResponse<Void>> timeout(AsyncRequestTimeoutException error) {
        return ResponseEntity.status(ErrorEnum.REQUEST_TIMEOUT.getStatus())
                .body(ApiResponse.failure(ErrorEnum.REQUEST_TIMEOUT));
    }

    /** 依赖故障不吞异常。 */
    @ExceptionHandler({DataAccessException.class, RedisConnectionFailureException.class})
    public ResponseEntity<ApiResponse<Void>> unavailable(Exception error) {
        log.error("数据服务暂时不可用", error);
        return ResponseEntity.status(ErrorEnum.SERVICE_UNAVAILABLE.getStatus())
                .body(ApiResponse.failure(ErrorEnum.SERVICE_UNAVAILABLE));
    }

    /** 路径存在但不支持该请求方法时保持 405，避免被兜底成 500；台账只读就靠它拦截写请求。 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> methodNotAllowed(HttpRequestMethodNotSupportedException error) {
        return ResponseEntity.status(ErrorEnum.METHOD_NOT_ALLOWED.getStatus())
                .body(ApiResponse.failure(ErrorEnum.METHOD_NOT_ALLOWED));
    }

    /** 未命中的路径返回 404，不落到未知错误分支。 */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<ApiResponse<Void>> notFound(Exception error) {
        return ResponseEntity.status(ErrorEnum.RESOURCE_NOT_FOUND.getStatus())
                .body(ApiResponse.failure(ErrorEnum.RESOURCE_NOT_FOUND));
    }

    /** 未知错误仅记录在服务端，前端只显示中文提示。 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unexpected(Exception error) {
        log.error("请求处理失败", error);
        return ResponseEntity.status(ErrorEnum.INTERNAL_ERROR.getStatus())
                .body(ApiResponse.failure(ErrorEnum.INTERNAL_ERROR));
    }
}
