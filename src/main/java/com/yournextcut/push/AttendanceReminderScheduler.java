package com.yournextcut.push;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 매일 20시(한국 시간) 출석 리마인더 (web-push.md 2장). 광고성이라 21시 전에 보냄. 키가 없으면 건너뜀 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.retention.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class AttendanceReminderScheduler {

    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final PushBroadcastService broadcastService;
    private final PushSender pushSender;

    @Scheduled(cron = "0 0 20 * * *", zone = "Asia/Seoul")
    public void run() {
        if (!pushSender.isEnabled()) {
            return;
        }
        try {
            PushSender.Result result = broadcastService.remindAttendance(ZonedDateTime.now(SEOUL));
            log.info("출석 리마인더: 대상 {} 성공 {} 만료 {} 실패 {}", result.targets(), result.sent(), result.gone(),
                    result.failed());
        } catch (RuntimeException e) {
            log.error("출석 리마인더 실패", e);
        }
    }
}
