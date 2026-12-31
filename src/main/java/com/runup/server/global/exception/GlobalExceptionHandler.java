package com.runup.server.global.exception;

import com.runup.server.global.common.ApiResponse;
import com.runup.server.global.common.ApiResponse.FieldErrorDetail;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * 모든 예외를 공통 응답 형식으로 바꾼다.
 * 없는 주소, 잘못된 메서드, 깨진 JSON 같은 Spring MVC 예외는 부모 클래스가 받아 handleExceptionInternal로 넘긴다.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Object> handleBusiness(BusinessException e) {
        return toResponse(e.getErrorCode(), List.of(), HttpHeaders.EMPTY);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception e) {
        log.error("Unhandled exception", e);
        return toResponse(ErrorCode.INTERNAL_ERROR, List.of(), HttpHeaders.EMPTY);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ErrorCode errorCode = toErrorCode(status);
        if (errorCode == ErrorCode.INTERNAL_ERROR) {
            log.error("Unhandled exception", e);
        }
        return toResponse(errorCode, toFieldErrors(e), headers);
    }

    private ResponseEntity<Object> toResponse(
            ErrorCode errorCode, List<FieldErrorDetail> errors, HttpHeaders headers) {
        return ResponseEntity.status(errorCode.getStatus())
                .headers(headers)
                .body(ApiResponse.fail(errorCode, errors));
    }

    private ErrorCode toErrorCode(HttpStatusCode status) {
        if (status.isSameCodeAs(HttpStatus.NOT_FOUND)) {
            return ErrorCode.NOT_FOUND;
        }
        if (status.isSameCodeAs(HttpStatus.METHOD_NOT_ALLOWED)) {
            return ErrorCode.METHOD_NOT_ALLOWED;
        }
        return status.is4xxClientError() ? ErrorCode.INVALID_INPUT : ErrorCode.INTERNAL_ERROR;
    }

    private List<FieldErrorDetail> toFieldErrors(Exception e) {
        return switch (e) {
            case MethodArgumentNotValidException ex -> ex.getBindingResult().getFieldErrors().stream()
                    .map(error -> new FieldErrorDetail(error.getField(), error.getDefaultMessage()))
                    .toList();
            case HandlerMethodValidationException ex -> ex.getParameterValidationResults().stream()
                    .flatMap(result -> result.getResolvableErrors().stream()
                            .map(error -> new FieldErrorDetail(
                                    result.getMethodParameter().getParameterName(), error.getDefaultMessage())))
                    .toList();
            case MissingServletRequestParameterException ex ->
                    List.of(new FieldErrorDetail(ex.getParameterName(), "필수 값입니다."));
            case MethodArgumentTypeMismatchException ex ->
                    List.of(new FieldErrorDetail(ex.getName(), "형식이 올바르지 않습니다."));
            default -> List.of();
        };
    }
}
