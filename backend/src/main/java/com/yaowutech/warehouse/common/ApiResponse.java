package com.yaowutech.warehouse.common;

import lombok.Value;

/**
 * 统一接口响应，错误保留真实 HTTP 状态。
 * @param <T> 数据类型
 * @author warehouse
 * @since 2026-12-11
 */
@Value
public class ApiResponse<T> {
    /** 成功响应的数据，失败时为空。 */
    T data;
    /** 失败响应的中文业务错误，成功时为空。 */
    ApiError error;

    /** 中文业务错误体。 */
    @Value
    public static class ApiError {
        /** 唯一业务错误码。 */
        String code;
        /** 可直接向前端展示的中文提示。 */
        String message;
    }

    /** 创建成功响应。 */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(data, null);
    }

    /** 创建失败响应，保留业务异常中的上下文提示。 */
    public static ApiResponse<Void> failure(ErrorEnum.ErrorException error) {
        return new ApiResponse<>(null, new ApiError(
                String.format("0x%04X", error.getError().getCode()), error.getMessage()));
    }

    /** 创建失败响应。 */
    public static ApiResponse<Void> failure(ErrorEnum error) {
        return new ApiResponse<>(null, new ApiError(
                String.format("0x%04X", error.getCode()), error.getMessage()));
    }
}
