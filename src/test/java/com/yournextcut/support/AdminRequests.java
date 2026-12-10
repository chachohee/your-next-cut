package com.yournextcut.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.yournextcut.admin.AdminAuthorities;
import com.yournextcut.admin.AdminPrincipal;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * 관리자 기능 테스트용: 로그인된 관리자 + CSRF 토큰.
 * 로그인 과정 자체는 AdminAuthApiTest에서 확인하므로 여기서는 인증된 상태만 만듦.
 * 권한은 실제 요청처럼 AdminSessionFilter가 정함 (루트는 전부, 관리자는 DB에서 읽음)
 */
public final class AdminRequests {

    private AdminRequests() {
    }

    /** 루트 관리자 (모든 권한) */
    public static RequestPostProcessor admin() {
        return as(AdminPrincipal.root(AdminTestAccount.USERNAME));
    }

    /** DB 관리자 계정. 권한·상태는 그 계정의 DB 값 */
    public static RequestPostProcessor account(long adminId, String username, int sessionVersion) {
        return as(AdminPrincipal.account(adminId, username, sessionVersion));
    }

    private static RequestPostProcessor as(AdminPrincipal principal) {
        return request -> csrf().postProcessRequest(authentication(UsernamePasswordAuthenticationToken.authenticated(
                principal, null, List.of(new SimpleGrantedAuthority(AdminAuthorities.ADMIN))))
                .postProcessRequest(request));
    }
}
