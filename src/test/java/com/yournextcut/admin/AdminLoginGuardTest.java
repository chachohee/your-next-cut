package com.yournextcut.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yournextcut.global.error.BusinessException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class AdminLoginGuardTest {

    MutableClock clock = new MutableClock();
    AdminLoginGuard guard = new AdminLoginGuard(clock);

    @Test
    void 다섯_번_실패하면_15분_잠기고_지나면_풀린다() {
        for (int i = 0; i < AdminLoginGuard.MAX_FAILURES; i++) {
            guard.beginAttempt("admin"); // 실패로 끝났다고 봄 (recordSuccess 안 함)
        }
        assertThatThrownBy(() -> guard.beginAttempt("admin")).isInstanceOf(BusinessException.class);

        clock.advance(Duration.ofMinutes(14));
        assertThatThrownBy(() -> guard.beginAttempt("admin")).isInstanceOf(BusinessException.class);

        clock.advance(Duration.ofMinutes(2));
        assertThatCode(() -> guard.beginAttempt("admin")).doesNotThrowAnyException();
    }

    @Test
    void 성공하면_실패_횟수를_되돌린다() {
        for (int i = 0; i < AdminLoginGuard.MAX_FAILURES - 1; i++) {
            guard.beginAttempt("admin");
        }
        guard.beginAttempt("admin");
        guard.recordSuccess("admin");

        for (int i = 0; i < AdminLoginGuard.MAX_FAILURES; i++) {
            assertThatCode(() -> guard.beginAttempt("admin")).doesNotThrowAnyException();
        }
    }

    @Test
    void 잠금은_아이디별이라_다른_관리자는_로그인할_수_있다() {
        for (int i = 0; i < AdminLoginGuard.MAX_FAILURES; i++) {
            guard.beginAttempt("kim");
        }
        assertThatThrownBy(() -> guard.beginAttempt("kim")).isInstanceOf(BusinessException.class);

        assertThatCode(() -> guard.beginAttempt("admin")).doesNotThrowAnyException();
        assertThatCode(() -> guard.beginAttempt("lee")).doesNotThrowAnyException();
    }

    @Test
    void 아무_아이디나_넣어_기록을_밀어내도_잠긴_아이디는_풀리지_않는다() {
        for (int i = 0; i <= AdminLoginGuard.MAX_FAILURES; i++) {
            try {
                guard.beginAttempt("kim");
            } catch (BusinessException ignored) {
                // 6번째에 잠김
            }
        }
        for (int i = 0; i < AdminLoginGuard.MAX_ENTRIES + 100; i++) {
            guard.beginAttempt("random-" + i);
        }

        assertThat(guard.size()).isLessThanOrEqualTo(AdminLoginGuard.MAX_ENTRIES);
        assertThatThrownBy(() -> guard.beginAttempt("kim")).as("잠긴 기록은 지우지 않음").isInstanceOf(BusinessException.class);
    }

    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-05T00:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
