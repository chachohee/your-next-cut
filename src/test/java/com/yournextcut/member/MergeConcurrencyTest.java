package com.yournextcut.member;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.event.EventService;
import com.yournextcut.event.EventType;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.library.LibraryService;
import com.yournextcut.play.PlayService;
import com.yournextcut.support.CommittingIntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.visitor.Visitor;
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
 * 로그인할 때 기기 기록 합치기(VisitorMerger, api.md 3.13)와 그 기기의 플레이 요청이 동시에 들어오는 상황을 실제 스레드로 재현.
 * EraseConcurrencyTest와 같은 방식: 합치기도 세션 → 방문자 순서로 잠그고 READ COMMITTED라 같은 위험이 있음.
 * 기대: 로그인은 항상 성공, 데드락 없음, 끝난 뒤 기기 방문자 이름으로 남은 기록이 하나도 없고,
 * 그 기기에서 만든 세션은 모두 대표 방문자 것이 됨(잃어버리는 기록 없음).
 * 플레이 요청은 성공하거나(합치기보다 먼저 커밋 → 같이 옮겨짐) 정해진 이유로 실패
 */
@CommittingIntegrationTest
class MergeConcurrencyTest {

    static final int ROUNDS = 30;

    /**
     * 합치기와 겹친 플레이 요청이 실패해도 되는 이유들. 프론트는 로그인이 끝나면 대표 방문자 ID로 바꾸므로,
     * 옛 기기 ID로 늦게 도착한 요청이 실패하는 것은 문제가 아님 (다시 하면 대표 방문자로 감)
     * - SESSION_NOT_OWNED: 세션이 먼저 대표 방문자로 옮겨진 뒤 옛 기기 ID로 선택
     * - CONCURRENT_CHOICE: 선택이 세션을 읽은 뒤 합치기가 세션 행을 바꿈(버전 충돌)
     * - VISITOR_NOT_FOUND / 방문자 FK: 기기 방문자가 지워진 뒤 시작·이벤트·보관
     */
    static final Set<ErrorCode> EXPECTED_CODES = Set.of(
            ErrorCode.SESSION_NOT_OWNED, ErrorCode.CONCURRENT_CHOICE, ErrorCode.VISITOR_NOT_FOUND);

    @Autowired
    MemberLoginService loginService;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    PlayService playService;

    @Autowired
    EventService eventService;

    @Autowired
    LibraryService libraryService;

    @Autowired
    EntityManager em;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    JdbcTemplate jdbc;

    PlayFixture f;
    UUID home;

    @BeforeEach
    void setUp() {
        tx.executeWithoutResult(status -> f = PlayFixture.create(em, true));
        home = newVisitor();
        tx.executeWithoutResult(status ->
                memberRepository.save(Member.signUp(SocialProvider.KAKAO, "1001", home, LocalDateTime.now())));
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM member");
        jdbc.update("DELETE FROM story_bookmark");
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

    /** 선택 API와 같은 순서(세션 UPDATE → 이벤트 INSERT)로 잠근 사이에 로그인. 합치기가 방문자를 먼저 잠그면 데드락 */
    @Test
    void 선택이_세션을_잠근_사이에_로그인해도_데드락_없이_다_옮겨진다() throws Exception {
        UUID device = newVisitor();
        Long sessionId = playService.start(f.episode.getId(), device).sessionId();
        CountDownLatch sessionLocked = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<?> choose = pool.submit(() -> tx.executeWithoutResult(status -> {
                jdbc.update("UPDATE play_session SET version = version + 1 WHERE id = ?", sessionId);
                sessionLocked.countDown();
                pause(300); // 그 사이 로그인이 세션 잠금을 기다림
                jdbc.update("INSERT INTO event_log (visitor_id, event_type, created_at) VALUES (?, 'CHOICE', NOW(6))",
                        device.toString());
            }));
            sessionLocked.await();
            Future<?> login = pool.submit(this.login(device));

            choose.get(); // 데드락이면 둘 중 하나가 여기서 예외
            login.get();
        }

        assertMovedAll(device, List.of(sessionId));
        assertThat(count("SELECT COUNT(*) FROM event_log WHERE visitor_id = ? AND event_type = 'CHOICE'", home))
                .as("합치기를 기다린 선택 이벤트도 대표 방문자로 옮겨짐").isOne();
    }

    /** 시작 API의 세션 INSERT는 방문자 행 공유 락(FK)을 먼저 잡음. 그 사이에 로그인 (REPEATABLE READ면 갭 락으로 데드락) */
    @Test
    void 시작이_방문자를_잠근_사이에_로그인해도_데드락_없이_다_옮겨진다() throws Exception {
        UUID device = newVisitor();
        Long first = playService.start(f.episode.getId(), device).sessionId();
        CountDownLatch visitorLocked = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Long> start = pool.submit(() -> tx.execute(status -> {
                jdbc.queryForList("SELECT id FROM visitor WHERE id = ? FOR SHARE", device.toString());
                visitorLocked.countDown();
                pause(300); // 그 사이 로그인이 세션을 잠그고 방문자 행을 기다림
                jdbc.update("""
                        INSERT INTO play_session (visitor_id, episode_id, started_at, current_scene_id, version)
                        VALUES (?, ?, NOW(6), ?, 0)
                        """, device.toString(), f.episode.getId(), f.s1.getId());
                return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
            }));
            visitorLocked.await();
            Future<?> login = pool.submit(this.login(device));

            Long second = start.get();
            login.get();
            // 시작이 먼저 커밋 → 합치기는 커밋된 두 세션을 모두 봄 (READ COMMITTED)
            assertMovedAll(device, List.of(first, second));
        }
    }

    @Test
    void 선택과_동시에_로그인해도_데드락_없이_다_옮겨진다() throws Exception {
        race("선택", device -> {
            Long sessionId = playService.start(f.episode.getId(), device).sessionId();
            return () -> playService.choose(sessionId, device, f.s1A.getId());
        });
    }

    @Test
    void 플레이_시작과_동시에_로그인해도_데드락_없이_다_옮겨진다() throws Exception {
        race("시작", device -> {
            Long sessionId = playService.start(f.episode.getId(), device).sessionId();
            playService.choose(sessionId, device, f.s1A.getId());
            return () -> playService.start(f.episode.getId(), device);
        });
    }

    @Test
    void 방문_이벤트와_동시에_로그인해도_데드락_없이_다_옮겨진다() throws Exception {
        race("방문 이벤트", device -> {
            playService.start(f.episode.getId(), device);
            return () -> eventService.record(device, EventType.VISIT, null, null);
        });
    }

    @Test
    void 보관과_동시에_로그인해도_데드락_없이_다_옮겨진다() throws Exception {
        race("보관", device -> {
            playService.start(f.episode.getId(), device);
            return () -> libraryService.bookmark(device, f.story.getId());
        });
    }

    interface Prepare {
        /** 기기 방문자 기록을 만들고, 로그인과 동시에 실행할 요청을 돌려줌 */
        Runnable prepare(UUID device);
    }

    private void race(String name, Prepare prepare) throws Exception {
        Map<String, Integer> outcomes = new TreeMap<>();
        List<Throwable> unexpected = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < ROUNDS; round++) {
                UUID device = newVisitor();
                Runnable action = prepare.prepare(device);
                CyclicBarrier barrier = new CyclicBarrier(2);

                Future<?> login = pool.submit(() -> at(barrier, login(device)));
                Future<?> play = pool.submit(() -> at(barrier, action));

                try {
                    login.get();
                } catch (ExecutionException e) {
                    unexpected.add(e.getCause()); // 로그인은 항상 성공해야 함
                }
                record(play, outcomes, unexpected::add);

                assertThat(leftUnder(device)).as("round %d 기기 이름으로 남은 기록", round).isZero();
            }
        }

        System.out.println("[로그인 합치기 + " + name + " " + ROUNDS + "회] 플레이 요청 결과: " + outcomes);
        assertThat(unexpected).as("데드락 등 예상하지 못한 예외").isEmpty();
        assertThat(count("SELECT COUNT(*) FROM play_session WHERE visitor_id <> ?", home))
                .as("모든 세션이 대표 방문자 것").isZero();
    }

    private Runnable login(UUID device) {
        return () -> {
            var result = loginService.login(SocialProvider.KAKAO, "1001", device, LocalDateTime.now());
            assertThat(result).hasValueSatisfying(r -> assertThat(r.visitorId()).isEqualTo(home));
        };
    }

    private static void record(Future<?> play, Map<String, Integer> outcomes, Consumer<Throwable> unexpected)
            throws InterruptedException {
        try {
            play.get();
            outcomes.merge("성공(같이 옮겨짐)", 1, Integer::sum);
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
        return message.contains("fk_play_session_visitor") || message.contains("fk_event_log_visitor")
                || message.contains("fk_story_bookmark_visitor");
    }

    private void assertMovedAll(UUID device, List<Long> sessionIds) {
        assertThat(leftUnder(device)).isZero();
        for (Long sessionId : sessionIds) {
            assertThat(jdbc.queryForObject("SELECT visitor_id FROM play_session WHERE id = ?", String.class, sessionId))
                    .isEqualTo(home.toString());
        }
    }

    /** 기기 방문자 이름으로 남은 행: 방문자·세션·이벤트·보관함 */
    private long leftUnder(UUID device) {
        String id = device.toString();
        return jdbc.queryForObject("""
                SELECT (SELECT COUNT(*) FROM visitor WHERE id = ?)
                     + (SELECT COUNT(*) FROM play_session WHERE visitor_id = ?)
                     + (SELECT COUNT(*) FROM event_log WHERE visitor_id = ?)
                     + (SELECT COUNT(*) FROM story_bookmark WHERE visitor_id = ?)
                """, Long.class, id, id, id, id);
    }

    private long count(String sql, UUID visitor) {
        return jdbc.queryForObject(sql, Long.class, visitor.toString());
    }

    private UUID newVisitor() {
        return tx.execute(status -> {
            Visitor visitor = Visitor.create(null, null, null, LocalDateTime.now());
            em.persist(visitor);
            return visitor.getId();
        });
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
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
