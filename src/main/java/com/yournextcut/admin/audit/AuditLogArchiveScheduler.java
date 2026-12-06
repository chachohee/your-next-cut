package com.yournextcut.admin.audit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 매년 1월 2일 새벽 4시(한국 시간)에 이력 보관. 1일은 새해 첫날이라 피함.
 * 저장소가 없는 서버(로컬 개발)는 건너뜀. 실패하면 에러 로그만 남기고, 기록은 DB에 그대로 있으니 다음 해나 수동으로 다시 돌림
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.audit.archive.enabled", havingValue = "true", matchIfMissing = true)
public class AuditLogArchiveScheduler {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final AuditLogArchiver archiver;
    private final ArchiveStorage storage;

    @Scheduled(cron = "0 0 4 2 1 *", zone = "Asia/Seoul")
    public void run() {
        if (!storage.isAvailable()) {
            log.info("파일 저장소가 설정되지 않아 관리자 수정 이력 보관을 건너뜀");
            return;
        }
        try {
            log.info("관리자 수정 이력 보관: {}", archiver.archive(LocalDate.now(KOREA), storage));
        } catch (RuntimeException e) {
            log.error("관리자 수정 이력 보관 실패. 기록은 DB에 그대로 있음", e);
        }
    }
}
