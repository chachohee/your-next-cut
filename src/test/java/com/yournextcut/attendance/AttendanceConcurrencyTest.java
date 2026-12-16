package com.yournextcut.attendance;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.Member;
import com.yournextcut.member.SocialProvider;
import com.yournextcut.support.CommittingIntegrationTest;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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

/** 보상 날(7일째)에 출석을 여러 번 동시에 눌러도(더블 클릭, 두 기기) 출석 1번·포인트 1번 */
@CommittingIntegrationTest
class AttendanceConcurrencyTest {

    static final int THREADS = 8;
    static final LocalDate DAY1 = LocalDate.of(2026, 12, 1);

    @Autowired
    AttendanceService attendanceService;

    @Autowired
    EntityManager em;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    JdbcTemplate jdbc;

    UUID visitorId;
    long memberId;

    @BeforeEach
    void setUp() {
        tx.executeWithoutResult(status -> {
            Visitor visitor = Visitor.create(null, null, null, LocalDateTime.now());
            em.persist(visitor);
            Member member = Member.signUp(SocialProvider.KAKAO, "attendance-concurrency", visitor.getId(),
                    LocalDateTime.now());
            em.persist(member);
            em.flush();
            visitorId = visitor.getId();
            memberId = member.getId();
        });
        for (int i = 0; i < 6; i++) {
            attendanceService.attend(visitorId, DAY1.plusDays(i), LocalDateTime.now());
        }
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM attendance WHERE member_id = ?", memberId);
        jdbc.update("DELETE FROM point_ledger WHERE member_id = ?", memberId);
        jdbc.update("DELETE FROM point_account WHERE member_id = ?", memberId);
        jdbc.update("DELETE FROM member WHERE id = ?", memberId);
        jdbc.update("DELETE FROM visitor WHERE id = ?", visitorId.toString());
    }

    @Test
    void 보상_날에_동시에_눌러도_출석_한_번_포인트_한_번() throws Exception {
        LocalDate day7 = DAY1.plusDays(6);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                try {
                    return attendanceService.attend(visitorId, day7, LocalDateTime.now());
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

        assertThat(results.stream().filter(r -> r instanceof BusinessException be
                && be.getErrorCode() == ErrorCode.ALREADY_ATTENDED)).hasSize(THREADS - 1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM attendance WHERE member_id = ?", Long.class, memberId))
                .isEqualTo(7);
        assertThat(jdbc.queryForObject("SELECT balance FROM point_account WHERE member_id = ?", Integer.class,
                memberId)).isEqualTo(100);
    }
}
