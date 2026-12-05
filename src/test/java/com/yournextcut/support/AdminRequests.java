package com.yournextcut.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.yournextcut.admin.AdminAuthenticationProvider;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * 관리자 기능 테스트용: 로그인된 관리자 + CSRF 토큰.
 * 로그인 과정 자체는 AdminAuthApiTest에서 확인하므로 여기서는 인증된 상태만 만듦
 */
public final class AdminRequests {

    private AdminRequests() {
    }

    public static RequestPostProcessor admin() {
        return request -> csrf().postProcessRequest(
                user(AdminTestAccount.USERNAME).authorities(
                        new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                AdminAuthenticationProvider.ROLE_ADMIN)).postProcessRequest(request));
    }
}
