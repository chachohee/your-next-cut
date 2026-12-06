package com.yournextcut.admin;

import com.yournextcut.admin.account.AdminAccount;
import com.yournextcut.admin.account.AdminAccountRepository;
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
 * 관리자 로그인 (api.md 4.0, 4.0-3): 아이디가 루트(환경 변수)면 루트로, 아니면 관리자 계정(DB)에서 찾음.
 * 회원 테이블·권한 컬럼과 분리돼 있어 요청으로 관리자 권한을 얻을 방법이 없음 (security.md 8번)
 *
 * <p>어느 경우든 BCrypt 비교를 정확히 1번 함. 없는 아이디도 가짜 해시와 비교해서 응답 시간으로 아이디가 있는지 알 수 없게.
 * 비활성 계정도 같은 실패로 응답 (계정 상태를 알려주지 않음)
 */
@Slf4j
@Component
public class AdminAuthenticationProvider implements AuthenticationProvider {

    private final AdminProperties properties;
    private final AdminAccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public AdminAuthenticationProvider(AdminProperties properties, AdminAccountRepository accountRepository,
                                       PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
        if (!properties.isConfigured()) {
            log.warn("루트 관리자(ADMIN_USERNAME, ADMIN_PASSWORD_HASH)가 설정되지 않아 루트 로그인이 막혀 있습니다.");
        }
    }

    public Authentication authenticate(String username, String password) {
        if (isRootUsername(username)) {
            if (!passwordEncoder.matches(password, properties.passwordHash())) {
                throw new BadCredentialsException("관리자 로그인 실패");
            }
            return authenticated(AdminPrincipal.root(username));
        }

        AdminAccount account = accountRepository.findByUsername(username).orElse(null);
        boolean passwordMatches = passwordEncoder.matches(password, account != null ? account.getPasswordHash() : dummyHash);
        if (account == null || !passwordMatches || !account.isEnabled()) {
            throw new BadCredentialsException("관리자 로그인 실패");
        }
        return authenticated(AdminPrincipal.account(account.getId(), account.getUsername(), account.getSessionVersion()));
    }

    /** Spring Security 기본 로그인 설정(임시 계정 자동 생성)이 끼어들지 않게 AuthenticationProvider로도 등록 */
    @Override
    public Authentication authenticate(Authentication authentication) {
        return authenticate(authentication.getName(), String.valueOf(authentication.getCredentials()));
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }

    /** 루트 아이디와 같은지. 시간 차이가 나지 않게 비교 */
    public boolean isRootUsername(String username) {
        return properties.isConfigured() && MessageDigest.isEqual(
                properties.username().getBytes(StandardCharsets.UTF_8), username.getBytes(StandardCharsets.UTF_8));
    }

    /** 세션에는 아이디와 버전만. 권한은 요청마다 AdminSessionFilter가 다시 정함 */
    private static Authentication authenticated(AdminPrincipal principal) {
        return UsernamePasswordAuthenticationToken.authenticated(
                principal, null, List.of(new SimpleGrantedAuthority(AdminAuthorities.ADMIN)));
    }
}
