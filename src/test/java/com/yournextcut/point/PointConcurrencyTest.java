package com.yournextcut.point;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.Member;
import com.yournextcut.member.SocialProvider;
import com.yournextcut.support.CommittingIntegrationTest;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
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
 * 한 회원의 포인트를 여러 요청이 동시에 쓰거나(더블 클릭, 두 기기) 같은 일로 동시에 적립하는 상황을 실제 스레드로 재현.
 * 기대: 잔액보다 많이 쓰이지 않고, 같은 ref_key는 한 번만 반영, 잔액 = 원장 합계
 */
@CommittingIntegrationTest
class PointConcurrencyTest {

    static final int THREADS = 8;
    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 12, 0);

    @Autowired
    PointLedger ledger;

    @Autowired
    EntityManager em;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    JdbcTemplate jdbc;

    long memberId;
    String visitorId;

    @BeforeEach
    void setUp() {
        tx.executeWithoutResult(status -> {
            Visitor visitor = Visitor.create(null, null, null, NOW);
            em.persist(visitor);
            Member member = Member.signUp(SocialProvider.KAKAO, "concurrency", visitor.getId(), NOW);
            em.persist(member);
            em.flush();
            memberId = member.getId();
            visitorId = visitor.getId().toString();
        });
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM point_ledger WHERE member_id = ?", memberId);
        jdbc.update("DELETE FROM point_account WHERE member_id = ?", memberId);
        jdbc.update("DELETE FROM member WHERE id = ?", memberId);
        jdbc.update("DELETE FROM visitor WHERE id = ?", visitorId);
    }

    @Test
    void 동시에_써도_잔액보다_많이_쓰이지_않는다() throws Exception {
        ledger.earn(memberId, PointReason.ATTENDANCE, 100, "A", null, NOW);

        // 70씩 8번 동시에: 하나만 성공해야 함
        List<Object> results = runConcurrently(i -> () ->
                ledger.use(memberId, PointReason.EPISODE_PURCHASE, 70, "PURCHASE:" + i, NOW));

        assertThat(results.stream().filter(r -> r instanceof Long)).hasSize(1);
        assertThat(results.stream().filter(r -> r instanceof BusinessException be
                && be.getErrorCode() == ErrorCode.POINT_INSUFFICIENT)).hasSize(THREADS - 1);
        assertThat(balance()).isEqualTo(30);
        assertThat(ledgerSum()).isEqualTo(30);
    }

    @Test
    void 같은_일로_동시에_적립해도_한_번만_반영된다() throws Exception {
        List<Object> results = runConcurrently(i -> () ->
                ledger.earn(memberId, PointReason.ATTENDANCE, 10, "ATTENDANCE:2026-12-16", null, NOW));

        assertThat(results.stream().filter(Boolean.TRUE::equals)).hasSize(1);
        assertThat(results.stream().filter(Boolean.FALSE::equals)).hasSize(THREADS - 1);
        assertThat(balance()).isEqualTo(10);
        assertThat(ledgerSum()).isEqualTo(10);
    }

    /** 스레드마다 결과 또는 던진 예외. 시작 신호를 같이 줘서 최대한 겹치게 */
    private List<Object> runConcurrently(java.util.function.IntFunction<Callable<?>> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            Callable<?> call = task.apply(i);
            futures.add(pool.submit(() -> {
                start.await();
                try {
                    return call.call();
                } catch (Exception e) {
                    return e;
                }
            }));
        }
        start.countDown();
        List<Object> results = new ArrayList<>();
        for (Future<Object> f : futures) {
            results.add(f.get());
        }
        pool.shutdown();
        return results;
    }

    private int balance() {
        return jdbc.queryForObject("SELECT balance FROM point_account WHERE member_id = ?", Integer.class, memberId);
    }

    private int ledgerSum() {
        return jdbc.queryForObject("SELECT SUM(amount) FROM point_ledger WHERE member_id = ?", Integer.class, memberId);
    }
}
