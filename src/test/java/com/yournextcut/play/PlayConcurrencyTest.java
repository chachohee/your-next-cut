package com.yournextcut.play;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.support.CommittingIntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 같은 세션에 선택 요청이 동시에 두 번 들어오는 상황(더블 클릭, 두 탭)을 실제 스레드 두 개로 재현.
 * 기대: 한 번만 성공하고 선택 기록도 1줄. 나머지는 409 CONCURRENT_CHOICE(낙관적 락) 또는
 * 400 CHOICE_NOT_IN_CURRENT_SCENE(앞 요청이 이미 커밋된 뒤 읽음). 데드락이나 중복 기록은 없어야 함
 */
@CommittingIntegrationTest
class PlayConcurrencyTest {

    static final int ROUNDS = 20;

    @Autowired
    PlayService playService;

    @Autowired
    EntityManager em;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    JdbcTemplate jdbc;

    PlayFixture f;
    UUID visitorId;

    @BeforeEach
    void setUp() {
        tx.executeWithoutResult(status -> {
            f = PlayFixture.create(em, true);
            Visitor visitor = Visitor.create(null, null, null, LocalDateTime.now());
            em.persist(visitor);
            visitorId = visitor.getId();
        });
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM event_log");
        jdbc.update("DELETE FROM choice_log");
        jdbc.update("DELETE FROM choice_stat");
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
    void 같은_세션에_동시에_선택하면_한_번만_반영된다() throws Exception {
        Map<ErrorCode, Integer> failures = new EnumMap<>(ErrorCode.class);
        List<Throwable> unexpected = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < ROUNDS; round++) {
                Long sessionId = playService.start(f.episode.getId(), visitorId).sessionId();
                CyclicBarrier barrier = new CyclicBarrier(2);
                List<Future<?>> results = List.of(
                        pool.submit(() -> chooseAt(barrier, sessionId, f.s1A.getId())),
                        pool.submit(() -> chooseAt(barrier, sessionId, f.s1B.getId())));

                int successes = 0;
                for (Future<?> result : results) {
                    try {
                        result.get();
                        successes++;
                    } catch (java.util.concurrent.ExecutionException e) {
                        if (e.getCause() instanceof BusinessException be) {
                            failures.merge(be.getErrorCode(), 1, Integer::sum);
                        } else {
                            unexpected.add(e.getCause());
                        }
                    }
                }

                assertThat(successes).as("round %d 성공 수", round).isEqualTo(1);
                assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM choice_log WHERE session_id = ?",
                        Long.class, sessionId)).as("round %d 선택 기록 수", round).isEqualTo(1);
            }
        }

        System.out.println("[동시 선택 " + ROUNDS + "회] 실패 원인: " + failures);
        assertThat(unexpected).as("데드락 등 예상하지 못한 예외").isEmpty();
        assertThat(failures.keySet())
                .isSubsetOf(ErrorCode.CONCURRENT_CHOICE, ErrorCode.CHOICE_NOT_IN_CURRENT_SCENE);
    }

    private void chooseAt(CyclicBarrier barrier, Long sessionId, Long choiceId) {
        try {
            barrier.await();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        playService.choose(sessionId, visitorId, choiceId);
    }
}
