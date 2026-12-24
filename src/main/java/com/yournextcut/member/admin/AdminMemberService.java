package com.yournextcut.member.admin;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.Member;
import com.yournextcut.member.MemberRepository;
import com.yournextcut.member.admin.dto.AdminMemberResponse;
import com.yournextcut.member.admin.dto.AdminMemberResponse.Agreements;
import com.yournextcut.member.admin.dto.AdminMemberResponse.AttendanceDay;
import com.yournextcut.point.PointQueryService;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 회원 조회 (api.md 4.0-5). 보기만 함: 포인트 지급·회수는 사고가 나기 쉬워 필요해질 때 따로 만듦 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminMemberService {

    static final int ATTENDANCE_LIMIT = 30;
    private static final int VISIBLE_CHARS = 3;
    private static final String MASK = "****";

    private final MemberRepository memberRepository;
    private final PointQueryService pointQueryService;
    private final JdbcTemplate jdbc;

    public AdminMemberResponse find(long memberId, LocalDateTime now) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
        List<AttendanceDay> attendance = jdbc.query("""
                SELECT attend_date, streak, reward FROM attendance
                WHERE member_id = ? ORDER BY attend_date DESC LIMIT ?
                """, (rs, i) -> new AttendanceDay(rs.getDate("attend_date").toLocalDate(), rs.getInt("streak"),
                rs.getInt("reward")), memberId, ATTENDANCE_LIMIT);
        return new AdminMemberResponse(
                member.getId(),
                member.getProvider(),
                mask(member.getProviderUserId()),
                member.getCreatedAt(),
                member.getLastLoginAt(),
                new Agreements(member.getTermsAgreedAt(), member.getPrivacyAgreedAt(), member.getAgeConfirmedAt()),
                pointQueryService.summaryOf(memberId, now),
                attendance);
    }

    /** 앞 3글자 + ****. 뒤는 길이도 드러내지 않음. 3글자 이하면 전부 가림 */
    static String mask(String value) {
        return value.length() <= VISIBLE_CHARS ? MASK : value.substring(0, VISIBLE_CHARS) + MASK;
    }
}
