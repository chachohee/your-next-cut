package com.yournextcut.admin;

import com.yournextcut.admin.dto.AdminLoginRequest;
import com.yournextcut.admin.dto.AdminMeResponse;
import com.yournextcut.admin.dto.CsrfTokenResponse;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관리자 세션 로그인. 로그아웃은 Spring Security LogoutFilter가 처리 (SecurityConfig)
 *
 * <p>로그인 순서: GET /csrf → POST /login (CSRF 헤더) → 로그인하면 토큰이 바뀌므로 GET /csrf 다시
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminAuthenticationProvider authenticationProvider;
    private final AdminLoginGuard loginGuard;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfTokenRepository csrfTokenRepository;

    /** 프론트와 API 도메인이 달라 프론트가 API 쿠키를 읽을 수 없으므로, 토큰을 응답 본문으로 내림 */
    @GetMapping("/csrf")
    public CsrfTokenResponse csrf(CsrfToken token) {
        return new CsrfTokenResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/login")
    public ResponseEntity<Void> login(@Valid @RequestBody AdminLoginRequest body,
                                      HttpServletRequest request, HttpServletResponse response) {
        loginGuard.beginAttempt();
        Authentication authentication;
        try {
            authentication = authenticationProvider.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(body.username(), body.password()));
        } catch (AuthenticationException e) {
            throw new BusinessException(ErrorCode.ADMIN_LOGIN_FAILED); // 아이디·비밀번호 중 무엇이 틀렸는지 알려주지 않음
        }
        loginGuard.recordSuccess();

        // 세션 고정 공격 막기: 로그인 전 세션 id를 그대로 쓰지 않음
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        // 로그인 전에 받은 CSRF 토큰은 버림 (다음 요청에서 새로 만들어짐)
        csrfTokenRepository.saveToken(null, request, response);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public AdminMeResponse me(Authentication authentication) {
        return new AdminMeResponse(authentication.getName());
    }
}
