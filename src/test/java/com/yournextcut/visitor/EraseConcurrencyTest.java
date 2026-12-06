package com.yournextcut.visitor;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.event.EventService;
import com.yournextcut.event.EventType;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.play.PlayService;
import com.yournextcut.support.CommittingIntegrationTest;
import com.yournextcut.support.PlayFixture;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * "내 기록 지우기"와 같은 방문자의 플레이 요청(선택·시작·방문 이벤트)이 동시에 들어오는 상황을 실제 스레드로 재현.
 * 기대: 지우기는 항상 성공, 데드락 없음, 끝난 뒤 그 방문자의 기록이 하나도 남지 않음.
 * 플레이 요청은 성공하거나(지우기보다 먼저 커밋 → 같이 지워짐) 정해진 이유로 실패
 */
@CommittingIntegrationTest
class EraseConcurrencyTest {

    static final int ROUNDS = 30;

    /** 지우기와 겹친 플레이 요청이 실패해도 되는 이유들 */
    static final Set<ErrorCode> EXPECTED_CODES = Set.of(
            ErrorCode.CONCURRENT_CHOICE, ErrorCode.SESSION_NOT_FOUND, ErrorCode.VISITOR_NOT_FOUND);

    @Autowired
    VisitorErasureService erasureService;

    @Autowired
    PlayService playService;

    @Autowired
    EventService eventService;

    @Autowired
    EntityManager em;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    JdbcTemplate jdbc;

    PlayFixture f;

    @BeforeEach
    void setUp() {
        tx.executeWithoutResult(status -> f = PlayFixture.create(em, true));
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

    /**
     * 아래의 동시 실행 테스트들은 대부분 한쪽이 먼저 끝나 "잠금 순서"가 맞는지까지는 드러나지 않음(순서를 바꿔도 통과, 실측).
     * 그래서 겹치는 순간을 일부러 만듦: 선택 API와 같은 순서(세션 UPDATE → 이벤트 INSERT)로 잠그는 트랜잭션이
     * 세션을 쥐고 있는 사이에 지우기가 들어옴. 지우기가 방문자를 먼저 잠그면 여기서 데드락
     */
    @Test
    void 선택이_세션을_잠근_사이에_지우기가_와도_데드락_없이_다_지워진다() throws Exception {
        UUID visitorId = newVisitor();
        Long sessionId = playService.start(f.episode.getId(), visitorId).sessionId();
        CountDownLatch sessionLocked = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<?> choose = pool.submit(() -> tx.executeWithoutResult(status -> {
                // PlayService.choose의 flushSessionFirst와 같은 잠금: 세션 행 배타 락
                jdbc.update("UPDATE play_session SET version = version + 1 WHERE id = ?", sessionId);
                sessionLocked.countDown();
                pause(300); // 그 사이 지우기가 시작해 잠금을 기다림
                // 이어서 CHOICE 이벤트 INSERT: 방문자 행 공유 락(FK)
                jdbc.update("INSERT INTO event_log (visitor_id, event_type, created_at) VALUES (?, 'CHOICE', NOW(6))",
                        visitorId.toString());
            }));
            sessionLocked.await();
            Future<?> erase = pool.submit(() -> erasureService.erase(visitorId));

            choose.get(); // 데드락이면 둘 중 하나가 여기서 예외
            erase.get();
        }

        assertThat(remainingRows(visitorId)).isZero();
    }

    /**
     * 시작 API의 세션 INSERT는 방문자 행 공유 락(FK)을 먼저 잡고 세션 인덱스에 행을 넣음.
     * 그 사이에 지우기가 들어오는 순간을 일부러 만듦. 지우기가 기본 격리 수준(REPEATABLE READ)이면
     * 세션 범위의 빈자리(갭)까지 잠가 INSERT가 막히고, 지우기는 방문자 행을 기다려 데드락 (CI에서 처음 발견)
     */
    @Test
    void 시작이_방문자를_잠근_사이에_지우기가_와도_데드락_없이_다_지워진다() throws Exception {
        UUID visitorId = newVisitor();
        playService.start(f.episode.getId(), visitorId); // 지우기가 잠글 기존 세션
        CountDownLatch visitorLocked = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<?> start = pool.submit(() -> tx.executeWithoutResult(status -> {
                // 세션 INSERT의 FK 확인과 같은 잠금: 방문자 행 공유 락
                jdbc.queryForList("SELECT id FROM visitor WHERE id = ? FOR SHARE", visitorId.toString());
                visitorLocked.countDown();
                pause(300); // 그 사이 지우기가 세션을 잠그고 방문자 행을 기다림
                // 이어서 시작 API처럼 새 세션 INSERT (다른 세션 행은 읽지 않음)
                jdbc.update("""
                        INSERT INTO play_session (visitor_id, episode_id, started_at, current_scene_id, version)
                        VALUES (?, ?, NOW(6), ?, 0)
                        """, visitorId.toString(), f.episode.getId(), f.s1.getId());
            }));
            visitorLocked.await();
            Future<?> erase = pool.submit(() -> erasureService.erase(visitorId));

            start.get(); // 데드락이면 둘 중 하나가 여기서 예외
            erase.get();
        }

        assertThat(remainingRows(visitorId)).isZero();
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    void 선택과_동시에_지워도_데드락_없이_다_지워진다() throws Exception {
        race("선택", visitorId -> {
            Long sessionId = playService.start(f.episode.getId(), visitorId).sessionId();
            return () -> playService.choose(sessionId, visitorId, f.s1A.getId());
        });
    }

    @Test
    void 플레이_시작과_동시에_지워도_데드락_없이_다_지워진다() throws Exception {
        race("시작", visitorId -> {
            // 이미 플레이한 기록이 있는 상태에서 다른 회차를 새로 시작하는 것과 같음
            Long sessionId = playService.start(f.episode.getId(), visitorId).sessionId();
            playService.choose(sessionId, visitorId, f.s1A.getId());
            return () -> playService.start(f.episode.getId(), visitorId);
        });
    }

    @Test
    void 방문_이벤트와_동시에_지워도_데드락_없이_다_지워진다() throws Exception {
        race("방문 이벤트", visitorId -> {
            playService.start(f.episode.getId(), visitorId);
            return () -> eventService.record(visitorId, EventType.VISIT, null, null);
        });
    }

    interface Prepare {
        /** 방문자 기록을 만들고, 지우기와 동시에 실행할 요청을 돌려줌 */
        Runnable prepare(UUID visitorId);
    }

    private void race(String name, Prepare prepare) throws Exception {
        Map<String, Integer> outcomes = new TreeMap<>();
        List<Throwable> unexpected = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < ROUNDS; round++) {
                UUID visitorId = newVisitor();
                Runnable action = prepare.prepare(visitorId);
                CyclicBarrier barrier = new CyclicBarrier(2);

                Future<?> erase = pool.submit(() -> at(barrier, () -> erasureService.erase(visitorId)));
                Future<?> play = pool.submit(() -> at(barrier, action));

                try {
                    erase.get();
                } catch (ExecutionException e) {
                    unexpected.add(e.getCause()); // 지우기는 항상 성공해야 함
                }
                record(play, outcomes, unexpected::add);

                assertThat(remainingRows(visitorId)).as("round %d 남은 기록", round).isZero();
            }
        }

        System.out.println("[지우기 + " + name + " " + ROUNDS + "회] 플레이 요청 결과: " + outcomes);
        assertThat(unexpected).as("데드락 등 예상하지 못한 예외").isEmpty();
    }

    private static void record(Future<?> play, Map<String, Integer> outcomes, Consumer<Throwable> unexpected)
            throws InterruptedException {
        try {
            play.get();
            outcomes.merge("성공(같이 지워짐)", 1, Integer::sum);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof BusinessException be && EXPECTED_CODES.contains(be.getErrorCode())) {
                outcomes.merge(be.getErrorCode().name(), 1, Integer::sum);
            } else if (cause instanceof DataIntegrityViolationException dive && isVisitorForeignKey(dive)) {
                outcomes.merge("방문자 FK(→401)", 1, Integer::sum);
            } else {
                unexpected.accept(cause);
            }
        }
    }

    private static boolean isVisitorForeignKey(DataIntegrityViolationException e) {
        String message = String.valueOf(e.getMostSpecificCause().getMessage());
        return message.contains("fk_play_session_visitor") || message.contains("fk_event_log_visitor");
    }

    private UUID newVisitor() {
        return tx.execute(status -> {
            Visitor visitor = Visitor.create(null, null, null, LocalDateTime.now());
            em.persist(visitor);
            return visitor.getId();
        });
    }

    private long remainingRows(UUID visitorId) {
        String id = visitorId.toString();
        return jdbc.queryForObject("""
                SELECT (SELECT COUNT(*) FROM visitor WHERE id = ?)
                     + (SELECT COUNT(*) FROM play_session WHERE visitor_id = ?)
                     + (SELECT COUNT(*) FROM event_log WHERE visitor_id = ?)
                """, Long.class, id, id, id);
    }

    private static void at(CyclicBarrier barrier, Runnable task) {
        try {
            barrier.await();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        task.run();
    }
}
