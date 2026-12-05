package com.yournextcut.stat;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class ChoiceStatAggregatorTest {

    @Autowired
    ChoiceStatAggregator aggregator;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    PlayFixture f;
    long sessionId;
    LocalDateTime now = LocalDateTime.of(2026, 12, 5, 12, 0, 0);

    @BeforeEach
    void setUp() {
        f = PlayFixture.create(em, true);
        Visitor visitor = Visitor.create(null, null, null, now);
        em.persist(visitor);
        em.flush();
        jdbc.update("INSERT INTO play_session (visitor_id, episode_id, started_at, current_scene_id, version) "
                + "VALUES (?, ?, ?, ?, 0)", visitor.getId().toString(), f.episode.getId(),
                Timestamp.valueOf(now), f.s1.getId());
        sessionId = jdbc.queryForObject("SELECT MAX(id) FROM play_session", Long.class);
    }

    @Test
    void 쌓인_로그를_선택지별로_더한다() {
        log(f.s1A.getId(), now.minusMinutes(1));
        log(f.s1A.getId(), now.minusMinutes(1));
        log(f.s1B.getId(), now.minusMinutes(1));

        assertThat(aggregator.aggregate(now)).isEqualTo(3);

        assertThat(pickCount(f.s1A.getId())).isEqualTo(2);
        assertThat(pickCount(f.s1B.getId())).isEqualTo(1);
    }

    @Test
    void 다음_집계에는_새로_쌓인_로그만_더한다() {
        log(f.s1A.getId(), now.minusMinutes(2));
        aggregator.aggregate(now.minusMinutes(1));

        log(f.s1A.getId(), now.minusSeconds(30));
        log(f.s1B.getId(), now.minusSeconds(30));

        assertThat(aggregator.aggregate(now)).isEqualTo(2);
        assertThat(pickCount(f.s1A.getId())).isEqualTo(2); // 1 + 1 (처음 로그를 다시 세지 않음)
        assertThat(pickCount(f.s1B.getId())).isEqualTo(1);
    }

    @Test
    void 최근_5초_안의_로그는_다음_집계로_미룬다() {
        log(f.s1A.getId(), now.minusMinutes(1));
        log(f.s1B.getId(), now.minusSeconds(2)); // 아직 커밋 중일 수 있는 구간

        assertThat(aggregator.aggregate(now)).isEqualTo(1);
        assertThat(pickCount(f.s1B.getId())).isNull();

        assertThat(aggregator.aggregate(now.plusSeconds(10))).isEqualTo(1);
        assertThat(pickCount(f.s1B.getId())).isEqualTo(1);
    }

    @Test
    void 새_로그가_없으면_아무것도_바꾸지_않는다() {
        assertThat(aggregator.aggregate(now)).isZero();
        assertThat(jdbc.queryForObject("SELECT last_log_id FROM stat_checkpoint WHERE name = 'CHOICE_STAT'",
                Long.class)).isZero();
    }

    private void log(long choiceId, LocalDateTime createdAt) {
        jdbc.update("INSERT INTO choice_log (session_id, choice_id, created_at) VALUES (?, ?, ?)",
                sessionId, choiceId, Timestamp.valueOf(createdAt));
    }

    private Long pickCount(long choiceId) {
        return jdbc.query("SELECT pick_count FROM choice_stat WHERE choice_id = ?",
                rs -> rs.next() ? rs.getLong(1) : null, choiceId);
    }
}
