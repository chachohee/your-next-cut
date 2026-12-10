package com.yournextcut.admin;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 관리자 계정 1개. 회원과 분리해 DB가 아니라 환경 변수로 주입 (security.md 1·8번) */
@ConfigurationProperties("app.admin")
public record AdminProperties(String username, String passwordHash) {

    public boolean isConfigured() {
        return username != null && !username.isBlank() && passwordHash != null && !passwordHash.isBlank();
    }
}
