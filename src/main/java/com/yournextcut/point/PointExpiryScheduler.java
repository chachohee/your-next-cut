package com.yournextcut.point;

import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 매일 0시 10분(한국 시간) 유효기간이 지난 포인트 소멸. 회원 한 명씩 따로 트랜잭션 → 한 명이 실패해도 나머지는 진행,
 * 실패한 회원은 다음 날 다시 찾음. 유효기간을 아직 정하지 않아(적립 expires_at이 모두 NULL) 지금은 대상이 없음
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.retention.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class PointExpiryScheduler {

    private final PointLedger pointLedger;

    @Scheduled(cron = "0 10 0 * * *", zone = "Asia/Seoul")
    public void run() {
        LocalDateTime now = LocalDateTime.now();
        int done = 0;
        for (Long memberId : pointLedger.membersWithExpired(now)) {
            try {
                pointLedger.expire(memberId, now);
                done++;
            } catch (RuntimeException e) {
                log.error("포인트 소멸 실패: memberId={}. 다음 날 다시 시도", memberId, e);
            }
        }
        log.info("포인트 소멸: {}명", done);
    }
}
