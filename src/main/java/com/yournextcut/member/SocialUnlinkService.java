package com.yournextcut.member;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 탈퇴 전에 소셜 로그인 연결을 끊음 (compliance.md 20번). 기록을 지우는 DB 트랜잭션 밖에서 부름:
 * 외부 API를 기다리는 동안 방문자·세션 행을 잠가 두지 않기 위해
 *
 * <ul>
 *   <li>카카오: 연결 끊기 API 호출 (카카오 가이드 필수). 실패하면 탈퇴하지 않고 503 → 사용자가 다시 시도</li>
 *   <li>구글: 하지 않음. 토큰을 저장하지 않아 서버가 끊을 수단이 없고, 구글 가이드에 탈퇴 때 끊으라는 요구가 없음.
 *       사용자는 구글 계정 설정(타사 앱 연결)에서 직접 끊을 수 있음 → 처리방침·탈퇴 화면에 안내</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class SocialUnlinkService {

    private final MemberRepository memberRepository;
    private final KakaoUnlinkClient kakao;

    /** 이 방문자가 회원의 대표 방문자면 연결을 끊음. 회원이 아니면 아무것도 하지 않음 */
    public void unlinkIfMember(UUID visitorId) {
        memberRepository.findByVisitorId(visitorId)
                .filter(member -> member.getProvider() == SocialProvider.KAKAO)
                .ifPresent(member -> kakao.unlink(member.getProviderUserId()));
    }
}
