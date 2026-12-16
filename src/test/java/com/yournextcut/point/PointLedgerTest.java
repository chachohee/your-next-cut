package com.yournextcut.point;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.Member;
import com.yournextcut.member.SocialProvider;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.visitor.Visitor;
import com.yournextcut.visitor.VisitorErasureService;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 포인트 원장 (F-13, erd.md "포인트", api.md 3.19) */
@IntegrationTest
class PointLedgerTest {

    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 12, 0);

    @Autowired
    PointLedger ledger;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    VisitorErasureService erasureService;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    Visitor visitor;
    long memberId;

    @BeforeEach
    void setUp() {
        visitor = Visitor.create(null, null, null, NOW);
        em.persist(visitor);
        Member member = Member.signUp(SocialProvider.KAKAO, "12345", visitor.getId(), NOW);
        em.persist(member);
        em.flush();
        memberId = member.getId();
    }

    @Test
    void 적립하면_원장에_한_줄이_남고_잔액이_늘어난다() {
        assertThat(ledger.earn(memberId, PointReason.ATTENDANCE, 10, "ATTENDANCE:2026-12-16", null, NOW)).isTrue();
        assertThat(ledger.earn(memberId, PointReason.COUPON, 30, "COUPON:WELCOME", null, NOW)).isTrue();

        assertThat(balance()).isEqualTo(40);
        assertThat(jdbc.queryForList("SELECT balance_after FROM point_ledger WHERE member_id = ? ORDER BY id",
                Integer.class, memberId)).containsExactly(10, 40);
    }

    @Test
    void 같은_일로는_두_번_적립되지_않는다() {
        ledger.earn(memberId, PointReason.ATTENDANCE, 10, "ATTENDANCE:2026-12-16", null, NOW);

        assertThat(ledger.earn(memberId, PointReason.ATTENDANCE, 10, "ATTENDANCE:2026-12-16", null, NOW)).isFalse();
        assertThat(balance()).isEqualTo(10);
        assertThat(rows()).isEqualTo(1);
    }

    @Test
    void 소멸이_먼저_오는_적립부터_쓰고_소멸_없는_적립은_맨_나중에_쓴다() {
        ledger.earn(memberId, PointReason.COUPON, 100, "A", NOW.plusDays(10), NOW);
        ledger.earn(memberId, PointReason.ATTENDANCE, 100, "B", null, NOW);
        ledger.earn(memberId, PointReason.COUPON, 100, "C", NOW.plusDays(5), NOW);

        ledger.use(memberId, PointReason.EPISODE_PURCHASE, 150, "PURCHASE:1", NOW);

        assertThat(remaining("A")).isEqualTo(50);
        assertThat(remaining("B")).isEqualTo(100);
        assertThat(remaining("C")).isZero();
        assertThat(balance()).isEqualTo(150);
    }

    @Test
    void 잔액보다_많이_쓰면_400이고_아무것도_바뀌지_않는다() {
        ledger.earn(memberId, PointReason.ATTENDANCE, 100, "A", null, NOW);

        assertThatThrownBy(() -> ledger.use(memberId, PointReason.EPISODE_PURCHASE, 101, "PURCHASE:1", NOW))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.POINT_INSUFFICIENT);
        assertThat(balance()).isEqualTo(100);
        assertThat(rows()).isEqualTo(1);
    }

    @Test
    void 같은_구매로_두_번_쓰면_409() {
        ledger.earn(memberId, PointReason.ATTENDANCE, 100, "A", null, NOW);
        ledger.use(memberId, PointReason.EPISODE_PURCHASE, 30, "PURCHASE:1", NOW);

        assertThatThrownBy(() -> ledger.use(memberId, PointReason.EPISODE_PURCHASE, 30, "PURCHASE:1", NOW))
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.POINT_ALREADY_USED);
    }

    @Test
    void 영이나_음수는_적립도_사용도_안_된다() {
        assertThatThrownBy(() -> ledger.earn(memberId, PointReason.ATTENDANCE, 0, "A", null, NOW))
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        assertThatThrownBy(() -> ledger.use(memberId, PointReason.EPISODE_PURCHASE, -10, "B", NOW))
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    void 유효기간이_지난_포인트는_소멸_배치_전이라도_쓸_수_없다() {
        ledger.earn(memberId, PointReason.COUPON, 100, "A", NOW.minusDays(1), NOW.minusDays(31));
        ledger.earn(memberId, PointReason.ATTENDANCE, 20, "B", null, NOW);

        assertThatThrownBy(() -> ledger.use(memberId, PointReason.EPISODE_PURCHASE, 50, "PURCHASE:1", NOW))
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.POINT_INSUFFICIENT);
    }

    @Test
    void 소멸_배치는_지난_적립의_남은_양을_소멸_줄로_남기고_두_번_돌아도_한_번만() {
        ledger.earn(memberId, PointReason.COUPON, 100, "A", NOW.minusDays(1), NOW.minusDays(31));
        ledger.earn(memberId, PointReason.ATTENDANCE, 20, "B", null, NOW);

        assertThat(ledger.membersWithExpired(NOW)).containsExactly(memberId);
        ledger.expire(memberId, NOW);
        ledger.expire(memberId, NOW);

        assertThat(balance()).isEqualTo(20);
        assertThat(remaining("A")).isZero();
        assertThat(jdbc.queryForList("SELECT amount FROM point_ledger WHERE member_id = ? AND reason = 'EXPIRED'",
                Integer.class, memberId)).containsExactly(-100);
        assertThat(ledger.membersWithExpired(NOW)).isEmpty();
    }

    // ---- API 3.19

    @Test
    void 내_포인트는_잔액_소멸_예정_최근_내역을_보여준다() {
        ledger.earn(memberId, PointReason.ATTENDANCE, 10, "A", null, NOW.minusDays(1));
        ledger.earn(memberId, PointReason.COUPON, 30, "B", LocalDateTime.now().plusDays(30), NOW);

        assertThat(mvc.get().uri("/api/me/points").header("X-Visitor-Id", visitor.getId().toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.balance", v -> assertThat(v).isEqualTo(40))
                .hasPathSatisfying("$.expiring[0].amount", v -> assertThat(v).isEqualTo(30))
                .hasPathSatisfying("$.history[*].reason", v -> assertThat(v).isEqualTo(List.of("COUPON", "ATTENDANCE")))
                .hasPathSatisfying("$.history[0].balanceAfter", v -> assertThat(v).isEqualTo(40));
    }

    @Test
    void 처음이면_잔액_0() {
        assertThat(mvc.get().uri("/api/me/points").header("X-Visitor-Id", visitor.getId().toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.balance", v -> assertThat(v).isEqualTo(0))
                .hasPathSatisfying("$.history", v -> assertThat(v).isEqualTo(List.of()));
    }

    @Test
    void 회원이_아니면_401() {
        Visitor anonymous = Visitor.create(null, null, null, NOW);
        em.persist(anonymous);
        em.flush();

        assertThat(mvc.get().uri("/api/me/points").header("X-Visitor-Id", anonymous.getId().toString()))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("MEMBER_LOGIN_REQUIRED"));
    }

    @Test
    void 탈퇴하면_포인트도_지운다() {
        ledger.earn(memberId, PointReason.ATTENDANCE, 10, "A", null, NOW);

        // 탈퇴(api.md 3.11)의 지우기 단계. 카카오 연결 끊기는 KakaoUnlinkClientTest에서
        erasureService.erase(visitor.getId());
        assertThat(rows()).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM point_account WHERE member_id = ?", Long.class,
                memberId)).isZero();
    }

    private int balance() {
        return jdbc.queryForObject("SELECT balance FROM point_account WHERE member_id = ?", Integer.class, memberId);
    }

    private long rows() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM point_ledger WHERE member_id = ?", Long.class, memberId);
    }

    private int remaining(String refKey) {
        return jdbc.queryForObject("SELECT remaining FROM point_ledger WHERE member_id = ? AND ref_key = ?",
                Integer.class, memberId, refKey);
    }
}
