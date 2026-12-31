package com.runup.server.global.exception;

import lombok.Getter;

/**
 * 서비스에서 정해진 에러를 응답할 때 던진다. 예: throw new BusinessException(ErrorCode.NOT_FOUND)
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}
