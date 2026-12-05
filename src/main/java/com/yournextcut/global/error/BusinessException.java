package com.yournextcut.global.error;

import lombok.Getter;

/** 서비스 규칙 위반. GlobalExceptionHandler가 ErrorCode의 상태 코드와 code로 응답함. */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage());
    }

    /** 기본 메시지 대신 상황에 맞는 detail을 내릴 때 */
    public BusinessException(ErrorCode errorCode, String detail) {
        super(detail);
        this.errorCode = errorCode;
    }
}
