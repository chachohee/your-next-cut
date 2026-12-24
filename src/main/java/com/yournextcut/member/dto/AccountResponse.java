package com.yournextcut.member.dto;

import com.yournextcut.member.Member;
import com.yournextcut.member.SocialProvider;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

/**
 * 이 방문자가 회원의 대표 방문자인지와, 회원이면 내 계정 화면에 보여 줄 값 (api.md 3.15).
 * 서버가 가진 회원 정보 전부(로그인 식별자 원문 제외)라 처리방침에 적은 항목을 사용자가 직접 확인할 수 있음.
 * 익명이면 linked=false, 나머지 null.
 * memberId는 문의할 때 알려 주는 회원번호: 이름·이메일을 받지 않아 관리자가 회원을 찾을 값이 이것뿐 (api.md 4.0-5)
 */
public record AccountResponse(
        boolean linked,
        @Nullable Long memberId,
        @Nullable SocialProvider provider,
        @Nullable LocalDateTime joinedAt,
        @Nullable LocalDateTime lastLoginAt,
        @Nullable Agreements agreements) {

    /** 가입 때 받은 필수 동의 3개의 시각 */
    public record Agreements(LocalDateTime terms, LocalDateTime privacy, LocalDateTime age) {
    }

    public static AccountResponse of(Member member) {
        return new AccountResponse(true, member.getId(), member.getProvider(), member.getCreatedAt(), member.getLastLoginAt(),
                new Agreements(member.getTermsAgreedAt(), member.getPrivacyAgreedAt(), member.getAgeConfirmedAt()));
    }

    public static AccountResponse anonymous() {
        return new AccountResponse(false, null, null, null, null, null);
    }
}
