package com.yournextcut.admin;

import com.yournextcut.admin.account.AdminAccount;
import com.yournextcut.admin.account.AdminAccountService;
import com.yournextcut.admin.account.dto.AdminAccountRequests.ChangePasswordRequest;
import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.bind.annotation.PutMapping;

import com.yournextcut.admin.dto.AdminLoginRequest;
import com.yournextcut.admin.dto.AdminLoginResponse;
import com.yournextcut.admin.dto.AdminMeResponse;
import com.yournextcut.admin.dto.CsrfTokenResponse;
import com.yournextcut.admin.twofactor.AdminTwoFactorService;
import com.yournextcut.admin.twofactor.dto.TwoFactorDtos.OneTimeCodeRequest;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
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
 * <p>로그인 순서: GET /csrf → POST /login (CSRF 헤더) → (2단계 인증을 켰으면 POST /login/2fa) → 로그인하면 토큰이 바뀌므로 GET /csrf 다시
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminAuthController {

    /** 비밀번호만 확인된 로그인. 5분 안에 2단계를 마쳐야 함 */
    private static final String PENDING_LOGIN = AdminAuthController.class.getName() + ".pending";
    private static final Duration PENDING_LIFETIME = Duration.ofMinutes(5);

    private record PendingLogin(AdminPrincipal principal, Instant expiresAt) implements Serializable {
    }

    private final AdminAuthenticationProvider authenticationProvider;
    private final AdminLoginGuard loginGuard;
    private final AdminAccountService accountService;
    private final AdminTwoFactorService twoFactorService;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfTokenRepository csrfTokenRepository;

    /** 토큰을 쿠키로 두지 않고 응답 본문으로 내림. 프론트는 메모리에만 두고 바꾸는 요청의 헤더에 넣음 (admin/api.ts) */
    @GetMapping("/csrf")
    public CsrfTokenResponse csrf(CsrfToken token) {
        return new CsrfTokenResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/login")
    public ResponseEntity<AdminLoginResponse> login(@Valid @RequestBody AdminLoginRequest body,
                                      HttpServletRequest request, HttpServletResponse response) {
        loginGuard.beginAttempt(body.username());
        Authentication authentication;
        try {
            authentication = authenticationProvider.authenticate(body.username(), body.password());
        } catch (AuthenticationException e) {
            throw new BusinessException(ErrorCode.ADMIN_LOGIN_FAILED); // 아이디·비밀번호 중 무엇이 틀렸는지 알려주지 않음
        }
        AdminPrincipal principal = (AdminPrincipal) authentication.getPrincipal();
        request.setAttribute(AdminSessionFilter.ACTOR_ATTRIBUTE, principal); // 수정 이력의 "누가"
        if (twoFactorService.isEnabled(principal.username())) {
            // 센 아이디 그대로 되돌림: DB는 대소문자를 가리지 않아서, principal의 아이디로 되돌리면
            // "KIM", "Kim"으로 바꿔 로그인하며 kim의 숫자 실패 횟수를 줄일 수 있음
            loginGuard.cancelAttempt(body.username());
            // 아직 로그인이 아님: 인증 객체 대신 "비밀번호는 확인했음"만 세션에 둠
            request.getSession().setAttribute(PENDING_LOGIN,
                    new PendingLogin(principal, Instant.now().plus(PENDING_LIFETIME)));
            return ResponseEntity.ok(new AdminLoginResponse(true));
        }
        loginGuard.recordSuccess(body.username());
        completeLogin(principal, request, response);
        return ResponseEntity.noContent().build();
    }

    /** 2단계: 인증 앱의 6자리 숫자나 복구 코드. 틀린 횟수는 비밀번호 실패와 같이 셈 */
    @PostMapping("/login/2fa")
    public ResponseEntity<Void> loginTwoFactor(@Valid @RequestBody OneTimeCodeRequest body,
                                               HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute(PENDING_LOGIN) instanceof PendingLogin pending)
                || Instant.now().isAfter(pending.expiresAt())) {
            throw new BusinessException(ErrorCode.LOGIN_NOT_PENDING);
        }
        AdminPrincipal principal = pending.principal();
        request.setAttribute(AdminSessionFilter.ACTOR_ATTRIBUTE, principal);
        loginGuard.beginAttempt(principal.username());
        twoFactorService.verify(principal.username(), body.oneTimeCode());
        loginGuard.recordSuccess(principal.username());
        session.removeAttribute(PENDING_LOGIN);
        completeLogin(principal, request, response);
        return ResponseEntity.noContent().build();
    }

    private void completeLogin(AdminPrincipal principal, HttpServletRequest request, HttpServletResponse response) {
        if (principal.adminId() != null) {
            accountService.recordLogin(principal.adminId());
        }

        // 세션 고정 공격 막기: 로그인 전 세션 id를 그대로 쓰지 않음
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        // 로그인 전에 받은 CSRF 토큰은 버림 (다음 요청에서 새로 만들어짐)
        csrfTokenRepository.saveToken(null, request, response);
        saveSession(authenticated(principal), request, response);
    }

    /** 내 아이디·루트 여부·권한. 프론트가 메뉴를 숨기는 데 씀 (막는 것은 서버) */
    @GetMapping("/me")
    public AdminMeResponse me(@AuthenticationPrincipal AdminPrincipal principal) {
        if (principal.root()) {
            return new AdminMeResponse(principal.username(), true, List.of(AdminPermission.values()), false,
                    twoFactorService.isEnabled(principal.username()));
        }
        AdminAccount account = accountService.findWithPermissions(principal.adminId());
        return new AdminMeResponse(principal.username(), false, List.copyOf(account.permissionSet()),
                account.isPasswordChangeRequired(), twoFactorService.isEnabled(principal.username()));
    }

    /** 다른 세션은 끊고(세션 버전 +1) 지금 세션은 새 버전으로 다시 저장해 유지 */
    @PutMapping("/me/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal AdminPrincipal principal,
                                               @Valid @RequestBody ChangePasswordRequest body,
                                               HttpServletRequest request, HttpServletResponse response) {
        int sessionVersion = accountService.changeMyPassword(principal, body.currentPassword(), body.newPassword());
        AdminPrincipal renewed = AdminPrincipal.account(principal.adminId(), principal.username(), sessionVersion);
        saveSession(authenticated(renewed), request, response);
        return ResponseEntity.noContent().build();
    }

    private static Authentication authenticated(AdminPrincipal principal) {
        return UsernamePasswordAuthenticationToken.authenticated(
                principal, null, List.of(new SimpleGrantedAuthority(AdminAuthorities.ADMIN)));
    }

    private void saveSession(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
