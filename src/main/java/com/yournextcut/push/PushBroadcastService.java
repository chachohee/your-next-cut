package com.yournextcut.push;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.push.PushSender.Result;
import com.yournextcut.push.PushSender.Target;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 알림 보내기 (web-push.md 2·5장): 관리자 보내기(새 작품·공지)와 매일 출석 리마인더.
 * 받는 사람: 그 종류를 켠 구독, 광고성은 동의 시각이 있는 구독만. 보낸 결과는 push_broadcast에 남김
 */
@Service
@RequiredArgsConstructor
public class PushBroadcastService {

    static final Duration TTL = Duration.ofHours(24);
    static final String ATTENDANCE_URL = "/me"; // 출석 체크는 내 계정 화면
    static final String SYSTEM = "system";

    private final PushSender sender;
    private final JdbcTemplate jdbc;

    /** 관리자가 보내기 전에 보는 실제 문구와 받을 기기 수 */
    public record Preview(PushMessage message, int targets) {
    }

    public Preview preview(PushKind kind, String text, String url) {
        requireAdminKind(kind);
        return new Preview(PushMessage.of(kind, text, url), targets(kind).size());
    }

    /** @param now 한국 시간 */
    public Result broadcast(PushKind kind, String text, String url, String sentBy, ZonedDateTime now) {
        requireAdminKind(kind);
        if (kind.marketing() && PushMessage.isQuietHours(now)) {
            throw new BusinessException(ErrorCode.PUSH_QUIET_HOURS);
        }
        PushMessage message = PushMessage.of(kind, text, url);
        Result result = sender.send(targets(kind), target -> message, TTL, now.toInstant());
        record(message, sentBy, result, now);
        return result;
    }

    /**
     * 출석 리마인더: 어제 출석했고 오늘 아직 안 한 회원 (연속이 끊기기 직전). 문구에 그 사람의 연속 일수.
     * 오늘 자정까지만 의미가 있어 TTL을 자정까지로
     */
    public Result remindAttendance(ZonedDateTime now) {
        if (PushMessage.isQuietHours(now)) {
            throw new BusinessException(ErrorCode.PUSH_QUIET_HOURS);
        }
        LocalDate today = now.toLocalDate();
        Map<Long, Integer> streaks = new HashMap<>();
        List<Target> targets = jdbc.query("""
                SELECT ps.id, ps.endpoint, ps.p256dh, ps.auth, y.streak
                FROM push_subscription ps
                JOIN member m ON m.visitor_id = ps.visitor_id
                JOIN attendance y ON y.member_id = m.id AND y.attend_date = ?
                LEFT JOIN attendance t ON t.member_id = m.id AND t.attend_date = ?
                WHERE t.member_id IS NULL AND ps.attendance_enabled AND ps.marketing_agreed_at IS NOT NULL
                """, (rs, i) -> {
            streaks.put(rs.getLong("id"), rs.getInt("streak"));
            return toTarget(rs.getLong("id"), rs.getString("endpoint"), rs.getString("p256dh"), rs.getString("auth"));
        }, Date.valueOf(today.minusDays(1)), Date.valueOf(today));
        Duration untilMidnight = Duration.between(now, today.plusDays(1).atStartOfDay(now.getZone()));
        Result result = sender.send(targets, target -> attendanceMessage(streaks.get(target.id())), untilMidnight,
                now.toInstant());
        record(attendanceMessage(null), SYSTEM, result, now);
        return result;
    }

    static PushMessage attendanceMessage(Integer streak) {
        String text = streak == null
                ? "오늘 출석하면 연속 출석이 이어져요."
                : "연속 %d일째 출석 중이에요. 오늘 출석하면 %d일째!".formatted(streak, streak + 1);
        return PushMessage.of(PushKind.ATTENDANCE, text, ATTENDANCE_URL);
    }

    private List<Target> targets(PushKind kind) {
        // kind.column()은 enum에 고정된 컬럼 이름 (사용자 값이 아님)
        String sql = "SELECT id, endpoint, p256dh, auth FROM push_subscription WHERE " + kind.column()
                + (kind.marketing() ? " AND marketing_agreed_at IS NOT NULL" : "");
        return jdbc.query(sql, (rs, i) -> toTarget(rs.getLong("id"), rs.getString("endpoint"), rs.getString("p256dh"),
                rs.getString("auth")));
    }

    private static Target toTarget(long id, String endpoint, String p256dh, String auth) {
        return new Target(id, endpoint, p256dh, auth);
    }

    private void record(PushMessage message, String sentBy, Result result, ZonedDateTime now) {
        jdbc.update("""
                INSERT INTO push_broadcast (kind, title, body, url, sent_by, targets, sent, gone, failed, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, message.kind().name(), message.title(), message.body(), message.url(), sentBy, result.targets(),
                result.sent(), result.gone(), result.failed(), Timestamp.valueOf(now.toLocalDateTime()));
    }

    /** 출석 리마인더는 자동으로만 */
    private static void requireAdminKind(PushKind kind) {
        if (kind == PushKind.ATTENDANCE) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
    }
}
