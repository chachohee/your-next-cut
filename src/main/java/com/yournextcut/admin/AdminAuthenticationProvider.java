package com.yournextcut.admin;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 환경 변수의 관리자 계정 1개와 비교. 회원 테이블·권한 컬럼이 없으므로 요청으로 관리자 권한을 얻을 방법이 없음 (security.md 8번)
 * 아이디가 틀려도 BCrypt 비교를 똑같이 해서, 응답 시간으로 아이디가 맞았는지 알 수 없게 함
 */
@Slf4j
@Component
public class AdminAuthenticationProvider implements AuthenticationProvider {

    public static final String ROLE_ADMIN = "ROLE_ADMIN";

    private final AdminProperties properties;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public AdminAuthenticationProvider(AdminProperties properties, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
        if (!properties.isConfigured()) {
            log.warn("관리자 계정(ADMIN_USERNAME, ADMIN_PASSWORD_HASH)이 설정되지 않아 관리자 로그인이 막혀 있습니다.");
        }
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        String username = authentication.getName();
        String password = String.valueOf(authentication.getCredentials());

        boolean configured = properties.isConfigured();
        boolean usernameMatches = configured && MessageDigest.isEqual(
                properties.username().getBytes(StandardCharsets.UTF_8), username.getBytes(StandardCharsets.UTF_8));
        boolean passwordMatches = passwordEncoder.matches(password, configured ? properties.passwordHash() : dummyHash);

        if (!(configured && usernameMatches && passwordMatches)) {
            throw new BadCredentialsException("관리자 로그인 실패");
        }
        return UsernamePasswordAuthenticationToken.authenticated(
                username, null, List.of(new SimpleGrantedAuthority(ROLE_ADMIN)));
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
