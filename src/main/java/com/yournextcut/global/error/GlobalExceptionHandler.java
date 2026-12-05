package com.yournextcut.global.error;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * 모든 에러를 RFC 9457 ProblemDetail + code 필드로 응답.
 * Spring MVC 기본 예외(404, 405, 잘못된 JSON 등)는 부모 클래스가 ProblemDetail로 만들어 줌.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    public static final String CODE = "code";

    @ExceptionHandler(BusinessException.class)
    public ProblemDetail handleBusiness(BusinessException e) {
        ErrorCode errorCode = e.getErrorCode();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(errorCode.getStatus(), e.getMessage());
        problem.setProperty(CODE, errorCode.name());
        e.getProperties().forEach(problem::setProperty);
        return problem;
    }

    /** @Valid 검증 실패: 어떤 필드가 왜 틀렸는지 detail에 담음 */
    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .sorted()
                .reduce((a, b) -> a + ", " + b)
                .orElse(ErrorCode.INVALID_REQUEST.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty(CODE, ErrorCode.INVALID_REQUEST.name());
        return handleExceptionInternal(e, problem, headers, status, request);
    }

    /** 그 밖의 Spring MVC 예외(잘못된 JSON, 404 등)에도 code를 붙임 */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            @Nullable Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (body instanceof ProblemDetail problem
                && (problem.getProperties() == null || !problem.getProperties().containsKey(CODE))) {
            problem.setProperty(CODE, status.is5xxServerError()
                    ? ErrorCode.INTERNAL_ERROR.name()
                    : ErrorCode.INVALID_REQUEST.name());
        }
        return super.createResponseEntity(body, headers, status, request);
    }

    /** 예상하지 못한 예외: 내부 내용은 로그에만 남기고 응답에는 숨김 */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception e) {
        log.error("처리되지 않은 예외", e);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                ErrorCode.INTERNAL_ERROR.getStatus(), ErrorCode.INTERNAL_ERROR.getMessage());
        problem.setProperty(CODE, ErrorCode.INTERNAL_ERROR.name());
        return problem;
    }
}
