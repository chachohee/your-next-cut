package com.yournextcut.member;

import com.yournextcut.member.dto.LoginResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * 카카오·구글에서 돌아온 뒤 (api.md 3.12). 로그인 식별자는 authentication.getName():
 * application.yml의 user-name-attribute(카카오 id, 구글 sub). 그 밖의 프로필 값은 읽지 않음
 * <ul>
 *   <li>가입한 회원: 이 기기 기록을 합치고 결과를 세션에 둔 뒤 → /login/complete</li>
 *   <li>처음: 로그인 식별자만 세션에 두고 → /signup (동의를 받기 전에는 회원을 만들지 않음)</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class MemberLoginSuccessHandler implements AuthenticationSuccessHandler {

    static final String COMPLETE_PAGE = "/login/complete";
    static final String SIGNUP_PAGE = "/signup";

    private final MemberLoginService memberLoginService;
    private final MemberRepository memberRepository;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException {
        OAuth2AuthenticationToken token = (OAuth2AuthenticationToken) authentication;
        SocialProvider provider = SocialProvider.fromRegistrationId(token.getAuthorizedClientRegistrationId());
        String providerUserId = token.getName();

        HttpSession session = request.getSession();
        UUID deviceVisitorId = (UUID) session.getAttribute(MemberSession.DEVICE_VISITOR);
        session.removeAttribute(MemberSession.DEVICE_VISITOR);

        Optional<LoginResult> result =
                memberLoginService.login(provider, providerUserId, deviceVisitorId, LocalDateTime.now());
        if (result.isPresent()) {
            session.setAttribute(MemberSession.LOGIN_RESULT, result.get());
            session.setAttribute(MemberSession.MEMBER_ID, memberId(result.get()));
            response.sendRedirect(COMPLETE_PAGE);
        } else {
            session.setAttribute(MemberSession.PENDING_SIGNUP, new PendingSignup(provider, providerUserId));
            response.sendRedirect(SIGNUP_PAGE);
        }
    }

    private Long memberId(LoginResult result) {
        return memberRepository.findByVisitorId(result.visitorId()).orElseThrow().getId();
    }
}
