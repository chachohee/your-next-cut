package com.yournextcut.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yournextcut.attendance.dto.AttendanceResponse;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.Member;
import com.yournextcut.member.SocialProvider;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.visitor.Visitor;
import com.yournextcut.visitor.VisitorErasureService;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 출석 체크 (F-17, api.md 3.20). 날짜를 정해 서비스를 부르고, API는 오늘 날짜로 한 번씩 */
@IntegrationTest
class AttendanceApiTest {

    static final LocalDate DAY1 = LocalDate.of(2026, 12, 1);

    @Autowired
    AttendanceService attendanceService;

    @Autowired
    VisitorErasureService erasureService;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    Visitor visitor;
    long memberId;

    @BeforeEach
    void setUp() {
        visitor = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(visitor);
        Member member = Member.signUp(SocialProvider.KAKAO, "attendance", visitor.getId(), LocalDateTime.now());
        em.persist(member);
        em.flush();
        memberId = member.getId();
    }

    @Test
    void 연속_7일째에_100P_14일째에_120P() {
        List<Integer> rewards = attendDays(DAY1, 14);

        assertThat(rewards.get(6)).isEqualTo(100);
        assertThat(rewards.get(13)).isEqualTo(120);
        assertThat(rewards.stream().mapToInt(Integer::intValue).sum()).isEqualTo(220);
        assertThat(balance()).isEqualTo(220);
        assertThat(jdbc.queryForList("SELECT ref_key FROM point_ledger WHERE member_id = ? ORDER BY id",
                String.class, memberId)).containsExactly("ATTENDANCE:2026-12-07", "ATTENDANCE:2026-12-14");
    }

    @Test
    void 하루라도_빠지면_연속_1일부터_다음_보상도_다시_100P() {
        attendDays(DAY1, 6);
        // 12월 7일을 빠짐
        List<Integer> rewards = attendDays(DAY1.plusDays(7), 7);

        assertThat(rewards.get(6)).isEqualTo(100);
        assertThat(attendanceService.find(visitor.getId(), DAY1.plusDays(13)).streak()).isEqualTo(7);
        assertThat(balance()).isEqualTo(100);
    }

    @Test
    void 주기_28일을_채우면_다음_주기는_다시_100P부터() {
        List<Integer> rewards = attendDays(DAY1, 35);

        assertThat(rewards.stream().filter(r -> r > 0).toList()).containsExactly(100, 120, 140, 160, 100);
        AttendanceResponse day29 = attendanceService.find(visitor.getId(), DAY1.plusDays(28));
        assertThat(day29.cycleDay()).isEqualTo(1);
    }

    @Test
    void 하루에_한_번만() {
        attendanceService.attend(visitor.getId(), DAY1, LocalDateTime.now());

        assertThatThrownBy(() -> attendanceService.attend(visitor.getId(), DAY1, LocalDateTime.now()))
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ALREADY_ATTENDED);
    }

    @Test
    void 상태는_오늘_했는지_연속_일수_다음_보상까지_남은_날을_준다() {
        attendDays(DAY1, 5);
        LocalDate today = DAY1.plusDays(5);

        // 오늘 아직: 어제까지 5일 연속, 오늘 하면 6일째, 내일 하면 7일째 100P
        AttendanceResponse before = attendanceService.find(visitor.getId(), today);
        assertThat(before.attendedToday()).isFalse();
        assertThat(before.streak()).isEqualTo(5);
        assertThat(before.daysToNextReward()).isEqualTo(2);
        assertThat(before.nextReward()).isEqualTo(100);

        AttendanceResponse after = attendanceService.attend(visitor.getId(), today, LocalDateTime.now());
        assertThat(after.attendedToday()).isTrue();
        assertThat(after.streak()).isEqualTo(6);
        assertThat(after.rewardToday()).isZero();
        assertThat(after.daysToNextReward()).isEqualTo(1);
    }

    @Test
    void 이틀_이상_안_왔으면_연속_0() {
        attendDays(DAY1, 3);

        AttendanceResponse status = attendanceService.find(visitor.getId(), DAY1.plusDays(5));
        assertThat(status.streak()).isZero();
        assertThat(status.daysToNextReward()).isEqualTo(7);
    }

    // ---- API

    @Test
    void API로_출석하면_200_두_번째는_409() {
        assertThat(mvc.post().uri("/api/me/attendance").header("X-Visitor-Id", visitor.getId().toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.attendedToday", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.streak", v -> assertThat(v).isEqualTo(1));
        assertThat(mvc.post().uri("/api/me/attendance").header("X-Visitor-Id", visitor.getId().toString()))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("ALREADY_ATTENDED"));
    }

    @Test
    void 회원이_아니면_401() {
        Visitor anonymous = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(anonymous);
        em.flush();

        assertThat(mvc.post().uri("/api/me/attendance").header("X-Visitor-Id", anonymous.getId().toString()))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("MEMBER_LOGIN_REQUIRED"));
    }

    @Test
    void 탈퇴하면_출석_기록도_지운다() {
        attendDays(DAY1, 7);

        erasureService.erase(visitor.getId());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM attendance WHERE member_id = ?", Long.class, memberId))
                .isZero();
    }

    /** from부터 days일 연속 출석. 날마다 받은 포인트 */
    private List<Integer> attendDays(LocalDate from, int days) {
        return java.util.stream.IntStream.range(0, days)
                .mapToObj(i -> attendanceService.attend(visitor.getId(), from.plusDays(i), LocalDateTime.now()).rewardToday())
                .toList();
    }

    private int balance() {
        return jdbc.queryForObject("SELECT balance FROM point_account WHERE member_id = ?", Integer.class, memberId);
    }
}
