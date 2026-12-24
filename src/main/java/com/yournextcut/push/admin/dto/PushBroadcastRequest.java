package com.yournextcut.push.admin.dto;

import com.yournextcut.push.PushKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 관리자 알림 (api.md 4.0-6). 제목·광고 표시·수신거부 안내는 서버가 붙이므로 본문과 열 화면만 받음.
 * url은 우리 사이트 경로만: "/"로 시작하고 "//"(다른 사이트)나 "\"는 안 됨
 */
public record PushBroadcastRequest(
        @NotNull PushKind kind,
        @NotBlank @Size(max = 120) String text,
        @NotBlank @Size(max = 200) @Pattern(regexp = "^/(?![/\\\\])[^\\s\\\\]*$") String url) {
}
