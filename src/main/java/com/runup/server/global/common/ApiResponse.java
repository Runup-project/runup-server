package com.runup.server.global.common;

import com.runup.server.global.exception.ErrorCode;
import java.util.List;

/**
 * 모든 API의 공통 응답 형식. 값이 없어도 5개 필드를 항상 보낸다.
 */
public record ApiResponse<T>(
        boolean success,
        String code,
        String message,
        T data,
        List<FieldErrorDetail> errors
) {

    private static final String SUCCESS_CODE = "OK";
    private static final String SUCCESS_MESSAGE = "요청에 성공했습니다.";

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, SUCCESS_CODE, SUCCESS_MESSAGE, data, List.of());
    }

    public static ApiResponse<Void> fail(ErrorCode errorCode) {
        return fail(errorCode, List.of());
    }

    public static ApiResponse<Void> fail(ErrorCode errorCode, List<FieldErrorDetail> errors) {
        return new ApiResponse<>(false, errorCode.name(), errorCode.getMessage(), null, errors);
    }

    public record FieldErrorDetail(String field, String reason) {
    }
}
