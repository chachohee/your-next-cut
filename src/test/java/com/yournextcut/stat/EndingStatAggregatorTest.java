package com.yournextcut.stat;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class EndingStatAggregatorTest {

    @Autowired
    EndingStatAggregator aggregator;

    @Autowired
    EndingStatQuery query;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    PlayFixture f;
    Visitor visitor;
    LocalDateTime now = LocalDateTime.of(2026, 12, 7, 12, 0, 0);

    @BeforeEach
    void setUp() {
        f = PlayFixture.create(em, true);
        visitor = Visitor.create(null, null, null, now);
        em.persist(visitor);
        em.flush();
    }

    @Test
    void 끝난_세션을_엔딩별로_센다() {
        session(f.e1.getId());
        session(f.e1.getId());
        session(f.e2.getId());
        session(null); // 진행 중인 세션은 세지 않음

        assertThat(aggregator.recount(now)).isEqualTo(3);
        assertThat(query.reachCounts(List.of(f.episode.getId())))
                .containsEntry(f.e1.getId(), 2L)
                .containsEntry(f.e2.getId(), 1L);
        assertThat(query.lastRecountAt()).isEqualTo(now);
    }

    @Test
    void 매번_다시_세서_지워진_세션은_빠지고_0이_된다() {
        session(f.e1.getId());
        long erased = session(f.e2.getId());
        aggregator.recount(now);

        // 내 기록 지우기 (DELETE /api/me)로 세션이 사라짐
        jdbc.update("DELETE FROM play_session WHERE id = ?", erased);
        aggregator.recount(now.plusMinutes(1));

        assertThat(query.reachCounts(List.of(f.episode.getId())))
                .containsEntry(f.e1.getId(), 1L)
                .containsEntry(f.e2.getId(), 0L);
    }

    @Test
    void 다시_세도_더해지지_않는다() {
        session(f.e1.getId());
        aggregator.recount(now);
        aggregator.recount(now.plusMinutes(1));

        assertThat(query.reachCounts(List.of(f.episode.getId()))).containsEntry(f.e1.getId(), 1L);
    }

    private long session(Long endingSceneId) {
        Timestamp at = Timestamp.valueOf(now.minusMinutes(5));
        jdbc.update("""
                INSERT INTO play_session (visitor_id, episode_id, started_at, current_scene_id, finished_at, ending_scene_id, version)
                VALUES (?, ?, ?, ?, ?, ?, 0)
                """, visitor.getId().toString(), f.episode.getId(), at,
                endingSceneId == null ? f.s1.getId() : endingSceneId, endingSceneId == null ? null : at, endingSceneId);
        return jdbc.queryForObject("SELECT MAX(id) FROM play_session", Long.class);
    }
}
