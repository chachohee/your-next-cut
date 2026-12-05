package com.yournextcut.admin;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 관리자 비밀번호 대입 막기 (security.md 9번): 연속 5번 실패하면 15분 잠금.
 *
 * <p>시도를 <b>비밀번호 확인 전에</b> 실패로 먼저 셈. "확인 → 실패면 기록"으로 나누면 BCrypt 확인(약 0.1초) 동안
 * 동시에 보낸 요청이 모두 잠금 검사를 통과해 5번보다 많이 시도할 수 있음. 성공하면 0으로 되돌림.
 *
 * <p>관리자가 1명이라 계정별이 아니라 전체 하나로 셈. 서버 메모리라 서버가 여러 대면 대수만큼 시도 가능 (1대 운영)
 */
@Component
public class AdminLoginGuard {

    static final int MAX_FAILURES = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final Clock clock;
    private int failures;
    private Instant lockedUntil;

    @Autowired
    public AdminLoginGuard() {
        this(Clock.systemUTC());
    }

    AdminLoginGuard(Clock clock) {
        this.clock = clock;
    }

    /** 잠겨 있으면 429. 아니면 이번 시도를 실패로 미리 셈 */
    public synchronized void beginAttempt() {
        Instant now = clock.instant();
        if (lockedUntil != null) {
            if (now.isBefore(lockedUntil)) {
                throw new BusinessException(ErrorCode.ADMIN_LOGIN_LOCKED);
            }
            lockedUntil = null;
            failures = 0;
        }
        if (failures >= MAX_FAILURES) {
            lockedUntil = now.plus(LOCK_DURATION);
            throw new BusinessException(ErrorCode.ADMIN_LOGIN_LOCKED);
        }
        failures++;
    }

    public synchronized void recordSuccess() {
        failures = 0;
    }

    /** 테스트끼리 잠금 상태가 이어지지 않게 */
    public synchronized void reset() {
        failures = 0;
        lockedUntil = null;
    }
}
