package com.yournextcut.visitor;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * "내 기록 지우기" (compliance.md 20번)와 1년 동안 쓰지 않은 기록 지우기(개인정보처리방침 2번):
 * 방문자의 플레이 세션·선택 기록·이벤트·보관함·방문자 자신을 지움. 회원의 대표 방문자면 회원(로그인 식별자)도 지움.
 * 이미 집계된 선택 비율(choice_stat)은 누가 골랐는지 알 수 없는 합계라 남김.
 *
 * <p>동시에 들어오는 플레이 요청과 서로 기다리다 멈추지(데드락) 않게 잠금 순서를 맞춤:
 * <ol>
 *   <li>선택 API는 <b>세션 행</b>을 먼저 잠그고(UPDATE) 이벤트를 넣으며 <b>방문자 행</b>을 잠금(FK 공유 락).
 *       여기서도 세션 → 방문자 순서로 잠금. 반대로 하면 서로 상대가 쥔 행을 기다림 (EraseConcurrencyTest에서 실측)</li>
 *   <li>READ COMMITTED: 기본(REPEATABLE READ)이면 세션을 잠글 때 "이 방문자의 세션이 들어갈 자리"(갭)까지 잠금.
 *       시작 API는 세션 INSERT 때 방문자 행 공유 락(FK)을 먼저 잡고 그 자리에 넣으려 해서, 서로 상대를 기다림
 *       (CI에서 데드락 발생 → 테스트로 재현). 있는 행만 잠그면 충분함</li>
 *   <li>방문자 행을 잠근 뒤에는 새 세션·이벤트를 넣으려는 요청이 이 트랜잭션이 끝나길 기다렸다가 FK 오류로 끝남
 *       → GlobalExceptionHandler가 401 VISITOR_NOT_FOUND로 응답. 지운 뒤에 남는 기록이 없음</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class VisitorErasureService {

    private final JdbcTemplate jdbc;

    /** 내 기록 지우기: 방문자의 기록을 모두 지움. 없는 방문자면 401 VISITOR_NOT_FOUND */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void erase(UUID visitorId) {
        if (!lock(visitorId.toString())) {
            throw new BusinessException(ErrorCode.VISITOR_NOT_FOUND);
        }
        deleteAll(visitorId.toString());
    }

    /**
     * cutoff 이후로 쓴 적이 없을 때만 지움 (InactiveVisitorCleaner). 대상을 고른 뒤 지우기 전에 그 사람이 돌아왔을 수 있어서
     * 잠근 뒤 다시 확인함: 잠근 동안에는 새 세션·선택·이벤트가 들어오지 못하므로 확인한 결과가 지울 때까지 유지됨
     *
     * @return 지웠으면 true, 없거나 그사이 다시 쓴 방문자면 false
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean eraseIfInactive(UUID visitorId, LocalDateTime cutoff) {
        String id = visitorId.toString();
        if (!lock(id) || Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT " + ACTIVE_SINCE + " FROM visitor v WHERE v.id = ?", Boolean.class,
                cutoff, cutoff, cutoff, cutoff, cutoff, cutoff, id))) {
            return false;
        }
        deleteAll(id);
        return true;
    }

    /**
     * 방문자 v가 cutoff 이후로 쓴 적이 있는지 (파라미터 cutoff 6개). 화면을 열 때마다 VISIT 이벤트가 남으므로
     * 방문·플레이 시작·끝·선택·회원 로그인 중 하나라도 cutoff 이후면 "쓰는 중".
     * 고정된 SQL 조각이라 쿼리에 이어 붙여도 입력값이 SQL에 섞이지 않음 (값은 모두 ? 바인딩)
     */
    static final String ACTIVE_SINCE = """
            (v.first_seen_at >= ?
             OR EXISTS (SELECT 1 FROM event_log e WHERE e.visitor_id = v.id AND e.created_at >= ?)
             OR EXISTS (SELECT 1 FROM play_session ps WHERE ps.visitor_id = v.id
                        AND (ps.started_at >= ? OR ps.finished_at >= ?))
             OR EXISTS (SELECT 1 FROM choice_log cl JOIN play_session ps ON ps.id = cl.session_id
                        WHERE ps.visitor_id = v.id AND cl.created_at >= ?)
             OR EXISTS (SELECT 1 FROM member m WHERE m.visitor_id = v.id AND m.last_login_at >= ?))
            """;

    /** 1) 세션 → 2) 방문자 순서로 잠금. 진행 중인 선택·시작 요청이 있으면 끝날 때까지 기다림. 방문자가 없으면 false */
    private boolean lock(String id) {
        jdbc.queryForList("SELECT id FROM play_session WHERE visitor_id = ? FOR UPDATE", Long.class, id);
        List<String> visitor = jdbc.queryForList("SELECT id FROM visitor WHERE id = ? FOR UPDATE", String.class, id);
        return !visitor.isEmpty();
    }

    /** 자식 → 부모 순서로 지움 (FK). 회원의 대표 방문자면 회원도 지움 = 탈퇴 (api.md 3.11) */
    private void deleteAll(String id) {
        jdbc.update("""
                DELETE cl FROM choice_log cl
                JOIN play_session ps ON ps.id = cl.session_id
                WHERE ps.visitor_id = ?
                """, id);
        jdbc.update("DELETE FROM play_session WHERE visitor_id = ?", id);
        jdbc.update("DELETE FROM event_log WHERE visitor_id = ?", id);
        jdbc.update("DELETE FROM story_bookmark WHERE visitor_id = ?", id);
        jdbc.update("DELETE FROM push_subscription WHERE visitor_id = ?", id);
        // 탈퇴하면 출석·포인트·연 회차도 지움 (무상 지급이라 환불 없음, compliance.md 3번). 출석·원장·잔액·연 회차 → 회원 순서 (FK)
        jdbc.update("DELETE a FROM attendance a JOIN member m ON m.id = a.member_id WHERE m.visitor_id = ?", id);
        jdbc.update("DELETE pl FROM point_ledger pl JOIN member m ON m.id = pl.member_id WHERE m.visitor_id = ?", id);
        jdbc.update("DELETE pa FROM point_account pa JOIN member m ON m.id = pa.member_id WHERE m.visitor_id = ?", id);
        jdbc.update("DELETE ep FROM episode_purchase ep JOIN member m ON m.id = ep.member_id WHERE m.visitor_id = ?", id);
        jdbc.update("DELETE FROM member WHERE visitor_id = ?", id);
        jdbc.update("DELETE FROM visitor WHERE id = ?", id);
    }
}
