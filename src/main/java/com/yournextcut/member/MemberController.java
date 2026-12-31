package com.yournextcut.member;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.dto.AccountResponse;
import com.yournextcut.member.dto.LoginResult;
import com.yournextcut.member.dto.LoginStartResponse;
import com.yournextcut.member.dto.PendingSignupResponse;
import com.yournextcut.member.dto.SignupRequest;
import com.yournextcut.visitor.CurrentVisitor;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원 로그인·가입 (api.md 3.12~3.15).
 * 바꾸는 요청(POST)은 모두 X-Visitor-Id 헤더를 요구함: 다른 사이트는 이 헤더를 붙여 보낼 수 없어서 CSRF 토큰 대신이 됨 (security.md 8번)
 */
@RestController
@RequiredArgsConstructor
public class MemberController {

    /** Spring Security oauth2Login이 이 주소에서 카카오·구글 로그인 화면으로 보냄 (SecurityConfig) */
    public static final String AUTHORIZATION_BASE_URI = "/api/auth/oauth2/authorization";
    public static final String CALLBACK_BASE_URI = "/api/auth/oauth2/callback";

    private final MemberLoginService memberLoginService;
    private final MemberRepository memberRepository;

    /** 3.12 로그인 시작: 이 기기 방문자를 세션에 적어 두고, 이동할 주소를 알려 줌 */
    @PostMapping("/api/auth/login/{provider}")
    public LoginStartResponse start(@PathVariable String provider, @CurrentVisitor UUID visitorId,
            HttpSession session) {
        SocialProvider socialProvider = SocialProvider.fromRegistrationId(provider);
        session.removeAttribute(MemberSession.PENDING_SIGNUP);
        session.removeAttribute(MemberSession.LOGIN_RESULT);
        session.setAttribute(MemberSession.DEVICE_VISITOR, visitorId);
        return new LoginStartResponse(AUTHORIZATION_BASE_URI + "/" + socialProvider.registrationId());
    }

    /** 3.13 로그인 결과: /login/complete 화면이 한 번 읽어 감. 없거나 이미 읽었으면 409 LOGIN_NOT_PENDING */
    @GetMapping("/api/auth/result")
    public LoginResult result(HttpSession session) {
        LoginResult result = (LoginResult) session.getAttribute(MemberSession.LOGIN_RESULT);
        if (result == null) {
            throw new BusinessException(ErrorCode.LOGIN_NOT_PENDING);
        }
        session.removeAttribute(MemberSession.LOGIN_RESULT);
        return result;
    }

    /** 3.14 가입 동의 화면: 어떤 수단으로 가입하는지 */
    @GetMapping("/api/auth/signup")
    public PendingSignupResponse pendingSignup(HttpSession session) {
        return new PendingSignupResponse(pending(session).provider());
    }

    /**
     * 3.14 가입: 필수 동의 3개를 받고 회원을 만듦. 두 번 눌러 이미 가입됐으면(로그인 식별자 UNIQUE) 로그인으로 처리
     */
    @PostMapping("/api/auth/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginResult signUp(@Valid @RequestBody SignupRequest request, @CurrentVisitor UUID visitorId,
            HttpSession session) {
        PendingSignup pending = pending(session);
        LocalDateTime now = LocalDateTime.now();
        LoginResult result;
        try {
            result = memberLoginService.signUp(pending, visitorId, now);
        } catch (DataIntegrityViolationException e) {
            result = memberLoginService.login(pending.provider(), pending.providerUserId(), visitorId, now)
                    .orElseThrow(() -> e);
        }
        session.removeAttribute(MemberSession.PENDING_SIGNUP);
        session.setAttribute(MemberSession.MEMBER_ID,
                memberRepository.findByVisitorId(result.visitorId()).orElseThrow().getId());
        return result;
    }

    /** 3.15 이 기기가 회원으로 로그인돼 있는지 (= 지금 방문자가 회원의 대표 방문자인지)와 내 계정 화면 값 */
    @GetMapping("/api/me/account")
    public AccountResponse account(@CurrentVisitor UUID visitorId) {
        return memberRepository.findByVisitorId(visitorId)
                .map(AccountResponse::of)
                .orElseGet(AccountResponse::anonymous);
    }

    private static PendingSignup pending(HttpSession session) {
        PendingSignup pending = (PendingSignup) session.getAttribute(MemberSession.PENDING_SIGNUP);
        if (pending == null) {
            throw new BusinessException(ErrorCode.LOGIN_NOT_PENDING);
        }
        return pending;
    }
}
