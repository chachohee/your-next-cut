package com.yournextcut.admin;

import com.yournextcut.admin.account.AdminAccount;
import com.yournextcut.admin.account.AdminAccountService;
import com.yournextcut.admin.account.dto.AdminAccountRequests.ChangePasswordRequest;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.bind.annotation.PutMapping;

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
    private final AdminAccountService accountService;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfTokenRepository csrfTokenRepository;

    /** 토큰을 쿠키로 두지 않고 응답 본문으로 내림. 프론트는 메모리에만 두고 바꾸는 요청의 헤더에 넣음 (admin/api.ts) */
    @GetMapping("/csrf")
    public CsrfTokenResponse csrf(CsrfToken token) {
        return new CsrfTokenResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/login")
    public ResponseEntity<Void> login(@Valid @RequestBody AdminLoginRequest body,
                                      HttpServletRequest request, HttpServletResponse response) {
        loginGuard.beginAttempt(body.username());
        Authentication authentication;
        try {
            authentication = authenticationProvider.authenticate(body.username(), body.password());
        } catch (AuthenticationException e) {
            throw new BusinessException(ErrorCode.ADMIN_LOGIN_FAILED); // 아이디·비밀번호 중 무엇이 틀렸는지 알려주지 않음
        }
        loginGuard.recordSuccess(body.username());
        AdminPrincipal principal = (AdminPrincipal) authentication.getPrincipal();
        if (principal.adminId() != null) {
            accountService.recordLogin(principal.adminId());
        }
        request.setAttribute(AdminSessionFilter.ACTOR_ATTRIBUTE, principal); // 수정 이력의 "누가"

        // 세션 고정 공격 막기: 로그인 전 세션 id를 그대로 쓰지 않음
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        // 로그인 전에 받은 CSRF 토큰은 버림 (다음 요청에서 새로 만들어짐)
        csrfTokenRepository.saveToken(null, request, response);
        saveSession(authentication, request, response);
        return ResponseEntity.noContent().build();
    }

    /** 내 아이디·루트 여부·권한. 프론트가 메뉴를 숨기는 데 씀 (막는 것은 서버) */
    @GetMapping("/me")
    public AdminMeResponse me(@AuthenticationPrincipal AdminPrincipal principal) {
        if (principal.root()) {
            return new AdminMeResponse(principal.username(), true, List.of(AdminPermission.values()), false);
        }
        AdminAccount account = accountService.findWithPermissions(principal.adminId());
        return new AdminMeResponse(principal.username(), false, List.copyOf(account.permissionSet()),
                account.isPasswordChangeRequired());
    }

    /** 다른 세션은 끊고(세션 버전 +1) 지금 세션은 새 버전으로 다시 저장해 유지 */
    @PutMapping("/me/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal AdminPrincipal principal,
                                               @Valid @RequestBody ChangePasswordRequest body,
                                               HttpServletRequest request, HttpServletResponse response) {
        int sessionVersion = accountService.changeMyPassword(principal, body.currentPassword(), body.newPassword());
        AdminPrincipal renewed = AdminPrincipal.account(principal.adminId(), principal.username(), sessionVersion);
        saveSession(UsernamePasswordAuthenticationToken.authenticated(renewed, null,
                List.of(new SimpleGrantedAuthority(AdminAuthorities.ADMIN))), request, response);
        return ResponseEntity.noContent().build();
    }

    private void saveSession(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
