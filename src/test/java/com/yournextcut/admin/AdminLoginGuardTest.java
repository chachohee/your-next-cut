package com.yournextcut.admin;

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
            guard.beginAttempt(); // 실패로 끝났다고 봄 (recordSuccess 안 함)
        }
        assertThatThrownBy(guard::beginAttempt).isInstanceOf(BusinessException.class);

        clock.advance(Duration.ofMinutes(14));
        assertThatThrownBy(guard::beginAttempt).isInstanceOf(BusinessException.class);

        clock.advance(Duration.ofMinutes(2));
        assertThatCode(guard::beginAttempt).doesNotThrowAnyException();
    }

    @Test
    void 성공하면_실패_횟수를_되돌린다() {
        for (int i = 0; i < AdminLoginGuard.MAX_FAILURES - 1; i++) {
            guard.beginAttempt();
        }
        guard.beginAttempt();
        guard.recordSuccess();

        for (int i = 0; i < AdminLoginGuard.MAX_FAILURES; i++) {
            assertThatCode(guard::beginAttempt).doesNotThrowAnyException();
        }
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
