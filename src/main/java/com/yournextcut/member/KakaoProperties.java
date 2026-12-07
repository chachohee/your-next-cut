package com.yournextcut.member;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 카카오 연결 끊기(탈퇴)에 쓰는 값. 어드민 키는 환경 변수 KAKAO_ADMIN_KEY로만 넣음 (로그인 키와 같은 규칙).
 * 비어 있거나 not-set이면 카카오 회원 탈퇴가 503으로 실패함: 연결을 못 끊은 채 탈퇴됐다고 알리지 않기 위해
 */
@ConfigurationProperties("app.kakao")
public record KakaoProperties(String adminKey, String apiBaseUrl) {

    public boolean isConfigured() {
        return adminKey != null && !adminKey.isBlank() && !"not-set".equals(adminKey);
    }
}
