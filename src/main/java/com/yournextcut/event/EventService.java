package com.yournextcut.event;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * KPI 이벤트 기록. VISIT은 프론트가 API로 보내고,
 * START·CHOICE·ENDING은 플레이 API가 같은 트랜잭션 안에서 이 서비스를 호출해 기록함 (api.md 3.2)
 */
@Service
@RequiredArgsConstructor
public class EventService {

    private final EventLogRepository eventLogRepository;

    @Transactional
    public void record(UUID visitorId, EventType type, @Nullable String utmSource,
            @Nullable Map<String, Object> payload) {
        eventLogRepository.save(new EventLog(visitorId, type, utmSource, payload, LocalDateTime.now()));
    }
}
