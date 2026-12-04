package com.yournextcut.visitor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 로그인 없는 익명 방문자. id는 서버가 발급한 UUID이고 프론트가 X-Visitor-Id 헤더로 보냄 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Visitor {

    /** Hibernate는 MySQL에서 UUID를 BINARY(16)로 매핑하지만, 로그·쿼리에서 바로 읽히게 CHAR(36)로 저장 */
    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID id;

    private String firstUtmSource;

    private String firstUtmMedium;

    private String firstUtmCampaign;

    private LocalDateTime firstSeenAt;

    public Visitor(UUID id, String utmSource, String utmMedium, String utmCampaign, LocalDateTime firstSeenAt) {
        this.id = id;
        this.firstUtmSource = utmSource;
        this.firstUtmMedium = utmMedium;
        this.firstUtmCampaign = utmCampaign;
        this.firstSeenAt = firstSeenAt;
    }
}
