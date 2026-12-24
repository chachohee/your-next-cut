package com.yournextcut.push.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 구독 주소로 내 설정 찾기. 주소가 서버 접속 기록(쿼리 문자열)에 남지 않게 본문으로 받음 */
public record PushEndpointRequest(@NotBlank @Size(max = 2048) String endpoint) {
}
