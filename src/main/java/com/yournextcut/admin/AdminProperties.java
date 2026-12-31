package com.yournextcut.admin;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 관리자 계정 1개. 회원과 분리해 DB가 아니라 환경 변수로 주입 (security.md 1·8번)
 *
 * @param twoFactorKey 2단계 인증 비밀값을 암호화하는 키 (base64 32바이트). 비어 있으면 새로 켤 수 없고, 이미 켠 계정은 로그인이 막힘
 */
@ConfigurationProperties("app.admin")
public record AdminProperties(String username, String passwordHash, @Nullable String twoFactorKey) {

    public boolean isConfigured() {
        return username != null && !username.isBlank() && passwordHash != null && !passwordHash.isBlank();
    }
}
