package com.yournextcut.stat;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.support.CommittingIntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** 서버가 두 대 떠서 집계가 동시에 돌아도 같은 로그를 두 번 세지 않는지 (체크포인트 FOR UPDATE) */
@CommittingIntegrationTest
class ChoiceStatAggregatorConcurrencyTest {

    /** 집계 한 번이 충분히 오래 걸려야 두 실행이 실제로 겹침 (적으면 한쪽이 먼저 끝나 경합이 안 생김) */
    static final int LOGS = 65_536; // 2건에서 시작해 15번 두 배로 = 2^16

    @Autowired
    ChoiceStatAggregator aggregator;

    @Autowired
    EntityManager em;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.update("UPDATE stat_checkpoint SET last_log_id = 0");
        jdbc.update("DELETE FROM choice_stat");
        jdbc.update("DELETE FROM choice_log");
        jdbc.update("DELETE FROM play_session");
        jdbc.update("UPDATE episode SET start_scene_id = NULL");
        jdbc.update("UPDATE scene SET next_scene_id = NULL");
        jdbc.update("DELETE FROM choice");
        jdbc.update("DELETE FROM scene");
        jdbc.update("DELETE FROM episode");
        jdbc.update("DELETE FROM story_genre");
        jdbc.update("DELETE FROM story");
        jdbc.update("DELETE FROM visitor");
    }

    @Test
    void 두_서버가_동시에_집계해도_한_번씩만_센다() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        PlayFixture f = tx.execute(status -> {
            PlayFixture fixture = PlayFixture.create(em, true);
            Visitor visitor = Visitor.create(null, null, null, now);
            em.persist(visitor);
            em.flush();
            jdbc.update("INSERT INTO play_session (visitor_id, episode_id, started_at, current_scene_id, version) "
                    + "VALUES (?, ?, ?, ?, 0)", visitor.getId().toString(), fixture.episode.getId(),
                    Timestamp.valueOf(now), fixture.s1.getId());
            return fixture;
        });
        Long sessionId = jdbc.queryForObject("SELECT MAX(id) FROM play_session", Long.class);
        Timestamp oneMinuteAgo = Timestamp.valueOf(now.minusMinutes(1));
        jdbc.update("INSERT INTO choice_log (session_id, choice_id, created_at) VALUES (?, ?, ?), (?, ?, ?)",
                sessionId, f.s1A.getId(), oneMinuteAgo, sessionId, f.s1B.getId(), oneMinuteAgo);
        for (int i = 0; i < 15; i++) { // 한 줄씩 넣으면 수십 초 → 테이블을 스스로 복사해 두 배씩
            jdbc.update("INSERT INTO choice_log (session_id, choice_id, created_at) "
                    + "SELECT session_id, choice_id, created_at FROM choice_log");
        }

        CyclicBarrier barrier = new CyclicBarrier(2);
        long counted = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<Long>> results = List.of(
                    pool.submit(() -> {
                        barrier.await();
                        return aggregator.aggregate(now);
                    }),
                    pool.submit(() -> {
                        barrier.await();
                        return aggregator.aggregate(now);
                    }));
            for (Future<Long> result : results) {
                counted += result.get();
            }
        }

        assertThat(counted).as("두 서버가 반영한 로그 수의 합").isEqualTo(LOGS);
        assertThat(jdbc.queryForObject("SELECT SUM(pick_count) FROM choice_stat", Long.class)).isEqualTo(LOGS);
    }
}
