package com.yournextcut.purchase;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 방문자(회원의 대표 방문자)가 연 유료 회차 확인. 플레이 시작·작품 상세·엔딩 화면이 같이 씀 */
@Component
@RequiredArgsConstructor
public class PurchaseQuery {

    private final JdbcTemplate jdbc;

    public boolean isPurchased(UUID visitorId, Long episodeId) {
        return jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM episode_purchase p JOIN member m ON m.id = p.member_id
                               WHERE m.visitor_id = ? AND p.episode_id = ?)
                """, Boolean.class, visitorId.toString(), episodeId);
    }

    /** 이 작품에서 연 회차 id. 방문자가 없으면 빈 목록 */
    public Set<Long> purchasedEpisodeIds(@Nullable UUID visitorId, Long storyId) {
        if (visitorId == null) {
            return Set.of();
        }
        return new HashSet<>(jdbc.queryForList("""
                SELECT p.episode_id FROM episode_purchase p
                JOIN member m ON m.id = p.member_id
                JOIN episode e ON e.id = p.episode_id
                WHERE m.visitor_id = ? AND e.story_id = ?
                """, Long.class, visitorId.toString(), storyId));
    }
}
