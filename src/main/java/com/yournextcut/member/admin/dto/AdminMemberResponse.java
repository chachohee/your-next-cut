package com.yournextcut.member.admin.dto;

import com.yournextcut.member.SocialProvider;
import com.yournextcut.point.dto.PointSummaryResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 관리자 회원 조회 (api.md 4.0-5): 문의 처리에 필요한 것만.
 * 로그인 식별자(카카오 회원번호·구글 sub)는 문의 처리에 쓰지 않아 앞 3글자만 보여 줌
 */
public record AdminMemberResponse(
        long id,
        SocialProvider provider,
        String providerUserIdMasked,
        LocalDateTime joinedAt,
        LocalDateTime lastLoginAt,
        Agreements agreements,
        PointSummaryResponse points,
        List<AttendanceDay> attendance) {

    public record Agreements(LocalDateTime terms, LocalDateTime privacy, LocalDateTime age) {
    }

    /** 최근 출석. reward는 그날 받은 포인트 (보상 날이 아니면 0) */
    public record AttendanceDay(LocalDate date, int streak, int reward) {
    }
}
