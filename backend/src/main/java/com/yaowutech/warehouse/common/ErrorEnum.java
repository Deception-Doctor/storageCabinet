package com.yaowutech.warehouse.common;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * 统一维护十六进制业务错误码及中文提示；新增错误在末尾追加，已有编码保持稳定。
 * @author warehouse
 * @since 2026-12-11
 */
@Getter
@RequiredArgsConstructor
public enum ErrorEnum {
    INVALID_ARGUMENT(0x0001, "输入参数不符合要求，请检查后重试", HttpStatus.BAD_REQUEST),
    DUPLICATE_RECORD(0x0003, "该名称与类型的物料已存在，请刷新后重试", HttpStatus.CONFLICT),
    ACCESS_DENIED(0x0004, "没有访问此菜单或操作的权限", HttpStatus.FORBIDDEN),
    REQUEST_TIMEOUT(0x0005, "请求处理超时，请稍后重试", HttpStatus.GATEWAY_TIMEOUT),
    SERVICE_UNAVAILABLE(0x0006, "数据服务暂时不可用，请稍后重试", HttpStatus.SERVICE_UNAVAILABLE),
    INTERNAL_ERROR(0x0007, "处理失败，请稍后重试", HttpStatus.INTERNAL_SERVER_ERROR),
    METHOD_NOT_ALLOWED(0x0008, "该接口不支持此请求方法", HttpStatus.METHOD_NOT_ALLOWED),
    RESOURCE_NOT_FOUND(0x0009, "请求的接口不存在", HttpStatus.NOT_FOUND),
    MATERIAL_NOT_FOUND(0x0101, "物料不存在，请刷新后重试", HttpStatus.NOT_FOUND),
    STOCK_INSUFFICIENT(0x0102, "出库数量超过当前库存，请调整后重试", HttpStatus.CONFLICT);

    /** 唯一业务错误码。 */
    private final int code;
    /** 可直接向前端展示的中文提示。 */
    private final String message;
    /** 对应 HTTP 状态。 */
    private final HttpStatus status;

    /** 创建携带本错误上下文的业务异常。 */
    public ErrorException exception() {
        return new ErrorException(this, message);
    }

    /** 业务异常，由统一出口转换为响应体。 */
    @Getter
    public static class ErrorException extends RuntimeException {
        private final ErrorEnum error;
        private final String message;

        public ErrorException(ErrorEnum error, String message) {
            super(message);
            this.error = error;
            this.message = message;
        }
    }
}
