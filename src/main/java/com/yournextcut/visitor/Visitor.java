package com.yournextcut.visitor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

/**
 * 로그인 없는 익명 방문자. id는 서버가 발급한 UUID이고 프론트가 X-Visitor-Id 헤더로 보냄.
 *
 * <p>id를 직접 넣는 엔티티라 Spring Data의 save()가 기본적으로 "이미 있는 행"으로 보고
 * SELECT 후 merge 함. Persistable로 새 엔티티임을 알려 바로 INSERT(persist) 하게 함.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Visitor implements Persistable<UUID> {

    /** Hibernate는 MySQL에서 UUID를 BINARY(16)로 매핑하지만, 로그·쿼리에서 바로 읽히게 CHAR(36)로 저장 */
    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID id;

    private String firstUtmSource;

    private String firstUtmMedium;

    private String firstUtmCampaign;

    private LocalDateTime firstSeenAt;

    /** 만들 때 User-Agent로 본 로봇 여부 (V15). 운영 지표에서 뺌 */
    @Column(name = "is_bot")
    private boolean bot;

    @Transient
    @Getter(AccessLevel.NONE)
    private boolean isNew = true;

    public Visitor(UUID id, String utmSource, String utmMedium, String utmCampaign, LocalDateTime firstSeenAt) {
        this.id = id;
        this.firstUtmSource = utmSource;
        this.firstUtmMedium = utmMedium;
        this.firstUtmCampaign = utmCampaign;
        this.firstSeenAt = firstSeenAt;
    }

    /** 새 방문자 발급: UUID를 서버에서 만듦 */
    public static Visitor create(String utmSource, String utmMedium, String utmCampaign, LocalDateTime now) {
        return new Visitor(UUID.randomUUID(), utmSource, utmMedium, utmCampaign, now);
    }

    /** 방문자 발급 API: 로봇 여부를 같이 저장 */
    public static Visitor create(String utmSource, String utmMedium, String utmCampaign, boolean bot,
                                 LocalDateTime now) {
        Visitor visitor = create(utmSource, utmMedium, utmCampaign, now);
        visitor.bot = bot;
        return visitor;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    /** 저장했거나 DB에서 읽어 온 뒤에는 새 엔티티가 아님 */
    @PostPersist
    @PostLoad
    void markNotNew() {
        this.isNew = false;
    }
}
