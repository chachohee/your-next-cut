package com.yournextcut.purchase;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.MemberRepository;
import com.yournextcut.play.PlayService;
import com.yournextcut.point.PointLedger;
import com.yournextcut.point.PointReason;
import com.yournextcut.purchase.dto.PurchaseResponse;
import com.yournextcut.story.Episode;
import com.yournextcut.story.EpisodeRepository;
import com.yournextcut.story.PublishStatus;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 포인트로 유료 회차 열기 (F-16의 포인트 부분, api.md 3.22). 구매 기록과 포인트 사용이 한 트랜잭션
 * → 포인트만 빠지거나 회차만 열리는 일이 없음. 가격은 요청으로 받지 않고 서버가 정함 (security.md 4번).
 *
 * <p>READ COMMITTED: 회차·회원을 먼저 읽고 잔액 행을 잠그므로, 기본(REPEATABLE READ)이면 잠금을 기다리는 동안
 * 바뀐 잔액 대신 처음 읽은 때의 옛 잔액으로 계산함 (EpisodePurchaseConcurrencyTest)
 */
@Service
@RequiredArgsConstructor
public class EpisodePurchaseService {

    private final EpisodeRepository episodeRepository;
    private final MemberRepository memberRepository;
    private final PlayService playService;
    private final PointLedger pointLedger;
    private final JdbcTemplate jdbc;

    /** @param sessionMemberId 이 브라우저에서 로그인한 회원 (로그인한 지 오래돼 세션이 끝났으면 null) */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PurchaseResponse purchase(Long episodeId, UUID visitorId, @Nullable Long sessionMemberId,
            LocalDateTime now) {
        long memberId = memberRepository.findByVisitorId(visitorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_LOGIN_REQUIRED))
                .getId();
        // 방문자 UUID만 알아낸 사람이 남의 포인트를 쓰지 못하게 로그인 세션도 확인 (security.md 8번)
        if (sessionMemberId == null || sessionMemberId != memberId) {
            throw new BusinessException(ErrorCode.MEMBER_REAUTH_REQUIRED);
        }
        Episode episode = episodeRepository.findPlayable(episodeId, PublishStatus.PUBLISHED)
                .orElseThrow(() -> new BusinessException(ErrorCode.EPISODE_NOT_FOUND));
        if (episode.isFree()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "무료 회차는 열지 않아도 볼 수 있습니다.");
        }
        // 열어도 볼 수 없는 회차에 포인트를 쓰지 않게
        playService.requirePreviousFinished(episode, visitorId);

        // 회원의 잔액 행을 먼저 잠가 같은 회원의 요청을 차례로 처리 → 두 번 누르면 두 번째는 아래 PK에서 막힘
        pointLedger.lock(memberId, now);
        try {
            jdbc.update("INSERT INTO episode_purchase (member_id, episode_id, price, created_at) VALUES (?, ?, ?, ?)",
                    memberId, episodeId, Episode.POINT_PRICE, now);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.EPISODE_ALREADY_PURCHASED);
        }
        pointLedger.use(memberId, PointReason.EPISODE_PURCHASE, Episode.POINT_PRICE, "EPISODE:" + episodeId, now);
        return new PurchaseResponse(episodeId, Episode.POINT_PRICE, pointLedger.lock(memberId, now));
    }
}
