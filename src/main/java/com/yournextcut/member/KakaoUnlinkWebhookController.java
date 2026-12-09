package com.yournextcut.member;

import com.yournextcut.visitor.VisitorErasureService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 카카오 연결 해제 웹훅 (api.md 3.18, security.md 8번). 사용자가 카카오 쪽(카카오계정 연결된 서비스 관리, 카카오계정 탈퇴 등)에서
 * 이 서비스와의 연결을 끊으면 카카오가 알려 줌 → 우리 사이트 탈퇴와 똑같이 회원과 기록을 지움.
 * 우리 서버가 부른 연결 끊기(탈퇴 때 KakaoUnlinkClient)에는 오지 않음 (카카오 문서)
 *
 * <ul>
 *   <li>진짜 카카오 요청인지: Authorization 헤더가 {@code KakaoAK {대표 어드민 키}}인지 확인. 어드민 키는 카카오와 우리만 앎.
 *       틀리면 401, 아무것도 지우지 않음 (가짜 요청으로 남의 회원을 지울 수 없게)</li>
 *   <li>카카오 요구: 3초 안에 200. 회원이 없거나(이미 탈퇴) 지우다 실패해도 200 (카카오 문서 "에러가 발생해도 200").
 *       다시 보내 주지 않으므로 실패는 로그로 남기고, 남은 회원은 1년 미사용 삭제가 지움</li>
 *   <li>카카오에 다시 연결 끊기를 부르지 않음: 이미 끊긴 상태</li>
 *   <li>GET·POST 둘 다 받음: 카카오 문서가 GET/POST로 적고 있어 콘솔 설정에 상관없이 받음</li>
 * </ul>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class KakaoUnlinkWebhookController {

    public static final String PATH = "/api/auth/kakao/unlink";

    private final KakaoProperties kakao;
    private final MemberRepository memberRepository;
    private final VisitorErasureService visitorErasureService;

    @RequestMapping(path = PATH, method = {RequestMethod.GET, RequestMethod.POST})
    public ResponseEntity<Void> unlinked(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(name = "user_id", required = false) String userId,
            @RequestParam(name = "referrer_type", required = false) String referrerType) {
        if (!isFromKakao(authorization)) {
            log.warn("카카오 연결 해제 웹훅: 인증 헤더가 맞지 않아 거절");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (userId == null || userId.isBlank()) {
            return ResponseEntity.ok().build();
        }
        memberRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, userId)
                .ifPresent(member -> erase(member, referrerType));
        return ResponseEntity.ok().build();
    }

    private void erase(Member member, String referrerType) {
        try {
            visitorErasureService.erase(member.getVisitorId());
            // 회원번호는 남기지 않음 (개인정보). 어떤 경로로 끊었는지만
            log.info("카카오 연결 해제 웹훅: 회원 탈퇴 처리 (referrer_type={})", referrerType);
        } catch (RuntimeException e) {
            log.warn("카카오 연결 해제 웹훅: 지우지 못함 ({})", e.getClass().getSimpleName());
        }
    }

    /** 어드민 키가 설정돼 있고 헤더가 정확히 같을 때만. 비교 시간으로 키를 추측하지 못하게 MessageDigest.isEqual */
    private boolean isFromKakao(String authorization) {
        if (!kakao.isConfigured() || authorization == null) {
            return false;
        }
        byte[] expected = ("KakaoAK " + kakao.adminKey()).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, authorization.getBytes(StandardCharsets.UTF_8));
    }
}
