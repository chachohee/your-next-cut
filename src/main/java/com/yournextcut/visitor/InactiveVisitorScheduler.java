package com.yournextcut.visitor;

import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 매일 새벽 5시(한국 시간) 1년 쓰지 않은 기록 지우기. DB 백업(4시 30분, deploy.md) 뒤에 돌림.
 * 실패해도 다음 날 다시 찾아 지우므로 에러 로그만 남김
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.retention.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class InactiveVisitorScheduler {

    private final InactiveVisitorCleaner cleaner;

    @Scheduled(cron = "0 0 5 * * *", zone = "Asia/Seoul")
    public void run() {
        try {
            log.info("1년 쓰지 않은 방문자 기록 지움: {}명", cleaner.clean(LocalDateTime.now()));
        } catch (RuntimeException e) {
            log.error("1년 쓰지 않은 방문자 기록 지우기 실패. 다음 날 다시 시도", e);
        }
    }
}
