package com.yournextcut.point;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.MemberRepository;
import com.yournextcut.point.dto.PointSummaryResponse;
import com.yournextcut.point.dto.PointSummaryResponse.Entry;
import com.yournextcut.point.dto.PointSummaryResponse.Expiring;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 포인트 화면 (api.md 3.19). 회원만: 지금 방문자가 회원의 대표 방문자여야 함 (3.15와 같은 기준) */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PointQueryService {

    static final int HISTORY_LIMIT = 50;

    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbc;

    public PointSummaryResponse summary(UUID visitorId, LocalDateTime now) {
        long memberId = memberRepository.findByVisitorId(visitorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_LOGIN_REQUIRED))
                .getId();
        return summaryOf(memberId, now);
    }

    /** 회원 한 명의 잔액·소멸 예정·최근 내역. 내 포인트 화면과 관리자 회원 조회(api.md 4.0-5)가 같이 씀 */
    public PointSummaryResponse summaryOf(long memberId, LocalDateTime now) {
        Integer balance = jdbc.query("SELECT balance FROM point_account WHERE member_id = ?",
                rs -> rs.next() ? rs.getInt(1) : null, memberId);
        // 소멸 배치(매일) 전이라도 이미 지난 적립은 잔액·예정에서 빼고 보여줌
        List<Expiring> expiring = jdbc.query("""
                SELECT expires_at, SUM(remaining) AS amount FROM point_ledger
                WHERE member_id = ? AND remaining > 0 AND expires_at IS NOT NULL
                GROUP BY expires_at ORDER BY expires_at
                """, (rs, i) -> new Expiring(rs.getTimestamp("expires_at").toLocalDateTime(), rs.getInt("amount")),
                memberId);
        int expired = expiring.stream().filter(e -> !e.expiresAt().isAfter(now)).mapToInt(Expiring::amount).sum();
        List<Entry> history = jdbc.query("""
                SELECT id, reason, amount, balance_after, expires_at, created_at FROM point_ledger
                WHERE member_id = ? ORDER BY id DESC LIMIT ?
                """, (rs, i) -> {
            Timestamp expiresAt = rs.getTimestamp("expires_at");
            return new Entry(rs.getLong("id"), PointReason.valueOf(rs.getString("reason")), rs.getInt("amount"),
                    rs.getInt("balance_after"), expiresAt == null ? null : expiresAt.toLocalDateTime(),
                    rs.getTimestamp("created_at").toLocalDateTime());
        }, memberId, HISTORY_LIMIT);
        return new PointSummaryResponse(
                (balance == null ? 0 : balance) - expired,
                expiring.stream().filter(e -> e.expiresAt().isAfter(now)).toList(),
                history);
    }
}
