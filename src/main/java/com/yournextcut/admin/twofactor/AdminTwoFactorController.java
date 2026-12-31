package com.yournextcut.admin.twofactor;

import com.yournextcut.admin.AdminAuthenticationProvider;
import com.yournextcut.admin.AdminLoginGuard;
import com.yournextcut.admin.AdminPrincipal;
import com.yournextcut.admin.twofactor.dto.TwoFactorDtos.DisableRequest;
import com.yournextcut.admin.twofactor.dto.TwoFactorDtos.OneTimeCodeRequest;
import com.yournextcut.admin.twofactor.dto.TwoFactorDtos.RecoveryCodesResponse;
import com.yournextcut.admin.twofactor.dto.TwoFactorDtos.SetupRequest;
import com.yournextcut.admin.twofactor.dto.TwoFactorDtos.SetupResponse;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 내 2단계 인증 켜기·끄기 (api.md 4.0-7). 로그인한 관리자 본인 것만.
 * 켤 때도 끌 때도 비밀번호를 다시 확인: 자리를 비운 사이 열린 화면으로 바꾸지 못하게.
 * 틀린 시도는 로그인 실패와 같이 셈 (AdminLoginGuard)
 */
@RestController
@RequestMapping("/api/admin/me/2fa")
@RequiredArgsConstructor
class AdminTwoFactorController {

    /** 켜는 중인 비밀값. 숫자로 확인하기 전이라 서버 세션에만 둠 */
    private static final String SETUP_SECRET = AdminTwoFactorController.class.getName() + ".secret";

    private final AdminTwoFactorService twoFactorService;
    private final AdminAuthenticationProvider authenticationProvider;
    private final AdminLoginGuard loginGuard;

    @PostMapping("/setup")
    SetupResponse setup(@AuthenticationPrincipal AdminPrincipal principal, @Valid @RequestBody SetupRequest body,
                        HttpSession session) {
        String username = principal.username();
        byte[] secret = twoFactorService.newSecret(username);
        loginGuard.beginAttempt(username);
        checkPassword(username, body.password());
        loginGuard.recordSuccess(username);
        session.setAttribute(SETUP_SECRET, secret);
        return new SetupResponse(Totp.base32(secret), AdminTwoFactorService.otpauthUri(username, secret));
    }

    @PostMapping("/enable")
    RecoveryCodesResponse enable(@AuthenticationPrincipal AdminPrincipal principal,
                                 @Valid @RequestBody OneTimeCodeRequest body, HttpSession session) {
        if (!(session.getAttribute(SETUP_SECRET) instanceof byte[] secret)) {
            throw new BusinessException(ErrorCode.ADMIN_TWO_FACTOR_SETUP_REQUIRED);
        }
        var recoveryCodes = twoFactorService.enable(principal.username(), secret, body.oneTimeCode());
        session.removeAttribute(SETUP_SECRET);
        return new RecoveryCodesResponse(recoveryCodes);
    }

    @PostMapping("/disable")
    ResponseEntity<Void> disable(@AuthenticationPrincipal AdminPrincipal principal,
                                 @Valid @RequestBody DisableRequest body) {
        String username = principal.username();
        loginGuard.beginAttempt(username);
        checkPassword(username, body.password());
        twoFactorService.verify(username, body.oneTimeCode());
        loginGuard.recordSuccess(username);
        twoFactorService.disable(username);
        return ResponseEntity.noContent().build();
    }

    private void checkPassword(String username, String password) {
        try {
            authenticationProvider.authenticate(username, password);
        } catch (AuthenticationException e) {
            throw new BusinessException(ErrorCode.ADMIN_PASSWORD_INVALID, "비밀번호가 올바르지 않습니다.");
        }
    }
}
