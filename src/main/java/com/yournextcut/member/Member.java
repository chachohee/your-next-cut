package com.yournextcut.member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 회원 (V7, erd.md MEMBER). 로그인 식별자와 대표 방문자만 가짐.
 * 플레이 기록은 대표 방문자에 묶여 있어서 회원과 직접 연결하지 않음 (기록 합치기는 VisitorMerger)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private SocialProvider provider;

    private String providerUserId;

    /** 대표 방문자. 기록을 옮길 때 JDBC로 다루므로 연관관계 없이 id만 둠 (EventLog와 같은 방식) */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID visitorId;

    private LocalDateTime termsAgreedAt;

    private LocalDateTime privacyAgreedAt;

    private LocalDateTime ageConfirmedAt;

    private LocalDateTime createdAt;

    private LocalDateTime lastLoginAt;

    /** 가입: 필수 동의 3개를 모두 받은 뒤에만 만듦 (동의 시각 = 가입 시각) */
    public static Member signUp(SocialProvider provider, String providerUserId, UUID visitorId, LocalDateTime now) {
        Member member = new Member();
        member.provider = provider;
        member.providerUserId = providerUserId;
        member.visitorId = visitorId;
        member.termsAgreedAt = now;
        member.privacyAgreedAt = now;
        member.ageConfirmedAt = now;
        member.createdAt = now;
        member.lastLoginAt = now;
        return member;
    }

    public void recordLogin(LocalDateTime now) {
        this.lastLoginAt = now;
    }
}
