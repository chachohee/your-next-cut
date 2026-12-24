package com.yournextcut.visitor;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인할 때 이 기기의 익명 기록을 회원의 대표 방문자로 옮김 (api.md 3.13, erd.md MEMBER).
 * 플레이 세션·이벤트·보관함의 visitor_id만 바꾸면 선택 기록(세션에 묶임)도 같이 따라가고, 옮긴 뒤 빈 방문자는 지움.
 *
 * <p>이어보기는 "끝나지 않은 세션 중 id가 가장 큰 것"이라, 두 기기에 같은 회차를 하던 세션이 있으면
 * 나중에 시작한 쪽이 이어보기가 됨. 엔딩 도감은 두 기기에서 본 엔딩이 합쳐짐. 그래서 따로 고를 것이 없음
 *
 * <p>잠금 순서와 격리 수준은 VisitorErasureService와 같음(세션 → 방문자, READ COMMITTED):
 * 이 기기에서 진행 중인 선택·시작 요청과 서로 기다리다 멈추지 않게. 호출하는 쪽 트랜잭션(READ COMMITTED) 안에서만 씀
 */
@Component
@RequiredArgsConstructor
public class VisitorMerger {

    private final JdbcTemplate jdbc;

    /** @return 옮긴 플레이 세션 수. from 방문자가 없으면 0 */
    @Transactional(propagation = Propagation.MANDATORY)
    public int merge(UUID from, UUID to) {
        String fromId = from.toString();
        String toId = to.toString();
        jdbc.queryForList("SELECT id FROM play_session WHERE visitor_id = ? FOR UPDATE", Long.class, fromId);
        List<String> visitor = jdbc.queryForList("SELECT id FROM visitor WHERE id = ? FOR UPDATE", String.class, fromId);
        if (visitor.isEmpty()) {
            return 0;
        }
        int sessions = jdbc.update("UPDATE play_session SET visitor_id = ? WHERE visitor_id = ?", toId, fromId);
        jdbc.update("UPDATE event_log SET visitor_id = ? WHERE visitor_id = ?", toId, fromId);
        // 보관함: 두 기기에 같은 작품이 있으면 대표 방문자 쪽을 남기고(먼저 보관한 시각 유지), 나머지는 옮김
        jdbc.update("""
                INSERT INTO story_bookmark (visitor_id, story_id, created_at)
                SELECT * FROM (SELECT ? AS visitor_id, story_id, created_at AS moved_at
                               FROM story_bookmark WHERE visitor_id = ?) AS moved
                ON DUPLICATE KEY UPDATE created_at = LEAST(story_bookmark.created_at, moved.moved_at)
                """, toId, fromId);
        jdbc.update("DELETE FROM story_bookmark WHERE visitor_id = ?", fromId);
        // 이 기기의 알림 구독은 대표 방문자로 (endpoint가 유니크라 겹치지 않음)
        jdbc.update("UPDATE push_subscription SET visitor_id = ? WHERE visitor_id = ?", toId, fromId);
        jdbc.update("DELETE FROM visitor WHERE id = ?", fromId);
        return sessions;
    }
}
