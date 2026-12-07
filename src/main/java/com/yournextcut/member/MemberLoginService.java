package com.yournextcut.member;

import com.yournextcut.member.dto.LoginResult;
import com.yournextcut.visitor.Visitor;
import com.yournextcut.visitor.VisitorMerger;
import com.yournextcut.visitor.VisitorRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 로그인·가입 (api.md 3.12~3.14). 회원 1명 = 대표 방문자 1개.
 * 로그인하면 이 기기의 익명 기록을 대표 방문자로 옮기고, 프론트는 대표 방문자 UUID로 바꿔 씀.
 * 기록을 옮기는 VisitorMerger가 READ COMMITTED 트랜잭션을 요구해서 여기서 엶
 */
@Service
@RequiredArgsConstructor
public class MemberLoginService {

    private final MemberRepository memberRepository;
    private final VisitorRepository visitorRepository;
    private final VisitorMerger visitorMerger;

    /**
     * 카카오·구글에서 돌아왔을 때. 가입한 회원이면 이 기기 기록을 합치고 결과를, 처음이면 empty(→ 가입 동의 화면)
     *
     * @param deviceVisitorId 로그인을 누른 기기의 방문자 (없을 수 있음: 세션이 끊긴 채 돌아온 경우)
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Optional<LoginResult> login(SocialProvider provider, String providerUserId,
            @Nullable UUID deviceVisitorId, LocalDateTime now) {
        return memberRepository.findByProviderAndProviderUserId(provider, providerUserId)
                .map(member -> {
                    int merged = canMerge(deviceVisitorId, member)
                            ? visitorMerger.merge(deviceVisitorId, member.getVisitorId())
                            : 0;
                    member.recordLogin(now);
                    return new LoginResult(member.getVisitorId(), false, merged);
                });
    }

    /**
     * 가입 동의 후 회원을 만듦. 이 기기의 방문자를 그대로 대표 방문자로 써서 지금까지의 기록이 그대로 이어짐.
     * 이 기기가 이미 다른 회원의 대표 방문자면(그 회원으로 로그인한 채 다른 계정으로 가입) 새 방문자를 만듦
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LoginResult signUp(PendingSignup pending, UUID deviceVisitorId, LocalDateTime now) {
        UUID visitorId = memberRepository.existsByVisitorId(deviceVisitorId)
                ? visitorRepository.save(Visitor.create(null, null, null, now)).getId()
                : deviceVisitorId;
        memberRepository.saveAndFlush(
                Member.signUp(pending.provider(), pending.providerUserId(), visitorId, now));
        return new LoginResult(visitorId, true, 0);
    }

    /** 이 기기 방문자가 회원 것이 아닐 때만 합침: 다른 회원의 기록을 이 회원에게 옮기지 않게 */
    private boolean canMerge(@Nullable UUID deviceVisitorId, Member member) {
        return deviceVisitorId != null
                && !deviceVisitorId.equals(member.getVisitorId())
                && !memberRepository.existsByVisitorId(deviceVisitorId);
    }
}
