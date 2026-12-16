package com.yournextcut.attendance;

import com.yournextcut.attendance.dto.AttendanceResponse;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.MemberRepository;
import com.yournextcut.point.PointLedger;
import com.yournextcut.point.PointReason;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 출석 체크 (F-17, api.md 3.20). 회원만. 하루 한 번은 PK(member_id, attend_date)가 막고,
 * 보상 포인트는 출석과 같은 트랜잭션에서 원장(PointLedger)에 ATTENDANCE:{날짜}로 적립 → 출석만 되고 포인트가 빠지는 일이 없음
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AttendanceService {

    private final MemberRepository memberRepository;
    private final PointLedger pointLedger;
    private final JdbcTemplate jdbc;

    /**
     * 출석. 이미 오늘 출석했으면 409 ALREADY_ATTENDED (동시에 두 번 눌러도 PK로 한 번만).
     * 연속 일수는 어제 출석의 streak + 1, 어제가 없으면 1
     */
    public AttendanceResponse attend(UUID visitorId, LocalDate today, LocalDateTime now) {
        long memberId = memberId(visitorId);
        Integer yesterday = streakOn(memberId, today.minusDays(1));
        int streak = yesterday == null ? 1 : yesterday + 1;
        int reward = AttendanceRule.reward(streak);
        try {
            jdbc.update("""
                    INSERT INTO attendance (member_id, attend_date, streak, reward, created_at)
                    VALUES (?, ?, ?, ?, ?)
                    """, memberId, Date.valueOf(today), streak, reward, now);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.ALREADY_ATTENDED);
        }
        if (reward > 0) {
            // 유효기간은 아직 정하지 않음 [ ] → 소멸 없음
            pointLedger.earn(memberId, PointReason.ATTENDANCE, reward, "ATTENDANCE:" + today, null, now);
        }
        return status(memberId, today);
    }

    @Transactional(readOnly = true)
    public AttendanceResponse find(UUID visitorId, LocalDate today) {
        return status(memberId(visitorId), today);
    }

    /** 오늘 했으면 오늘까지, 아직이면 어제까지 이어지는 연속 (어제도 없으면 끊김 = 0) */
    private AttendanceResponse status(long memberId, LocalDate today) {
        Integer todayStreak = streakOn(memberId, today);
        boolean attendedToday = todayStreak != null;
        Integer yesterday = attendedToday ? null : streakOn(memberId, today.minusDays(1));
        int streak = attendedToday ? todayStreak : yesterday != null ? yesterday : 0;
        int cycleDay = AttendanceRule.cycleDay(streak);
        int daysToNext = AttendanceRule.daysToNextReward(streak);
        return new AttendanceResponse(attendedToday, streak, cycleDay,
                attendedToday ? AttendanceRule.reward(streak) : 0,
                daysToNext, AttendanceRule.reward(streak + daysToNext));
    }

    private Integer streakOn(long memberId, LocalDate date) {
        return jdbc.query("SELECT streak FROM attendance WHERE member_id = ? AND attend_date = ?",
                rs -> rs.next() ? rs.getInt(1) : null, memberId, Date.valueOf(date));
    }

    private long memberId(UUID visitorId) {
        return memberRepository.findByVisitorId(visitorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_LOGIN_REQUIRED))
                .getId();
    }
}
