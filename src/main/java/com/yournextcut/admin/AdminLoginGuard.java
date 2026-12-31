package com.yournextcut.admin;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 관리자 비밀번호 대입 막기 (security.md 9번): <b>같은 아이디로</b> 연속 5번 실패하면 그 아이디만 15분 잠금.
 * 관리자가 여러 명이라 아이디별로 셈: 한 명이 공격받아도 다른 관리자는 로그인할 수 있음 (Notion T-14)
 *
 * <p>시도를 <b>비밀번호 확인 전에</b> 실패로 먼저 셈. "확인 → 실패면 기록"으로 나누면 BCrypt 확인(약 0.1초) 동안
 * 동시에 보낸 요청이 모두 잠금 검사를 통과해 5번보다 많이 시도할 수 있음. 성공하면 그 아이디의 기록을 지움.
 *
 * <p>없는 아이디도 똑같이 셈 (응답 차이로 아이디가 있는지 알 수 없게). 아무 아이디나 바꿔 넣으면 기록이 쌓이므로
 * {@link #MAX_ENTRIES}를 넘으면 잠기지 않은 가장 오래된 기록부터 지움 (잠긴 기록을 밀어내 잠금을 푸는 공격 방지).
 * 서버 메모리라 서버가 여러 대면 대수만큼 시도 가능 (1대 운영)
 */
@Component
public class AdminLoginGuard {

    public static final int MAX_FAILURES = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    static final int MAX_ENTRIES = 10_000;

    private final Clock clock;
    private final Map<String, Attempts> attempts = new LinkedHashMap<>();

    @Autowired
    public AdminLoginGuard() {
        this(Clock.systemUTC());
    }

    AdminLoginGuard(Clock clock) {
        this.clock = clock;
    }

    /** 이 아이디가 잠겨 있으면 429. 아니면 이번 시도를 실패로 미리 셈 */
    public synchronized void beginAttempt(String username) {
        Instant now = clock.instant();
        Attempts current = attempts.get(username);
        if (current == null) {
            makeRoom(now);
            current = new Attempts();
            attempts.put(username, current);
        }
        if (current.lockedUntil != null) {
            if (now.isBefore(current.lockedUntil)) {
                throw new BusinessException(ErrorCode.ADMIN_LOGIN_LOCKED);
            }
            current.lockedUntil = null;
            current.failures = 0;
        }
        if (current.failures >= MAX_FAILURES) {
            current.lockedUntil = now.plus(LOCK_DURATION);
            throw new BusinessException(ErrorCode.ADMIN_LOGIN_LOCKED);
        }
        current.failures++;
    }

    public synchronized void recordSuccess(String username) {
        attempts.remove(username);
    }

    /**
     * 비밀번호는 맞았고 2단계 인증이 남음: 이번 시도만 실패에서 뺌. 기록을 지우지는 않음
     * (지우면 비밀번호를 아는 사람이 다시 로그인해 가며 6자리 숫자를 끝없이 넣어 볼 수 있음)
     */
    public synchronized void cancelAttempt(String username) {
        Attempts current = attempts.get(username);
        if (current != null && current.failures > 0) {
            current.failures--;
        }
    }

    /** 테스트끼리 잠금 상태가 이어지지 않게 */
    public synchronized void reset() {
        attempts.clear();
    }

    synchronized int size() {
        return attempts.size();
    }

    private void makeRoom(Instant now) {
        if (attempts.size() < MAX_ENTRIES) {
            return;
        }
        for (Iterator<Attempts> it = attempts.values().iterator(); it.hasNext(); ) {
            Attempts a = it.next();
            if (a.lockedUntil == null || !now.isBefore(a.lockedUntil)) {
                it.remove();
                return;
            }
        }
        // 모두 잠겨 있으면 지우지 않음 (그만큼 쌓으려면 BCrypt 확인을 수만 번 해야 함)
    }

    private static final class Attempts {
        int failures;
        Instant lockedUntil;
    }
}
