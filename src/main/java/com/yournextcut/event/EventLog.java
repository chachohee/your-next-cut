package com.yournextcut.event;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * KPI용 이벤트 로그. 쓰기만 하고 집계는 직접 SQL로 하므로
 * Visitor 연관관계 없이 id 값만 둠 (저장할 때 Visitor를 조회할 필요 없음).
 * 추가만 하는 로그라 @Immutable: Hibernate가 변경 감지를 하지 않음.
 * 없으면 payload의 Long 값이 JSON 스냅샷에서 Integer로 돌아와 INSERT 직후 UPDATE가 한 번 더 나감
 */
@Getter
@Entity
@Immutable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EventLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID visitorId;

    @Enumerated(EnumType.STRING)
    private EventType eventType;

    private String utmSource;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> payload;

    private LocalDateTime createdAt;

    public EventLog(UUID visitorId, EventType eventType, String utmSource, Map<String, Object> payload,
            LocalDateTime createdAt) {
        this.visitorId = visitorId;
        this.eventType = eventType;
        this.utmSource = utmSource;
        this.payload = payload == null ? null : new HashMap<>(payload);
        this.createdAt = createdAt;
    }
}
