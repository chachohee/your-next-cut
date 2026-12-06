package com.yournextcut.visitor;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * "내 기록 지우기" (compliance.md 20번): 방문자의 플레이 세션·선택 기록·이벤트·방문자 자신을 지움.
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

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void erase(UUID visitorId) {
        String id = visitorId.toString();

        // 1) 세션 → 2) 방문자 순서로 잠금. 진행 중인 선택·시작 요청이 있으면 끝날 때까지 기다림
        jdbc.queryForList("SELECT id FROM play_session WHERE visitor_id = ? FOR UPDATE", Long.class, id);
        List<String> visitor = jdbc.queryForList("SELECT id FROM visitor WHERE id = ? FOR UPDATE", String.class, id);
        if (visitor.isEmpty()) {
            throw new BusinessException(ErrorCode.VISITOR_NOT_FOUND);
        }

        // 자식 → 부모 순서로 지움 (FK)
        jdbc.update("""
                DELETE cl FROM choice_log cl
                JOIN play_session ps ON ps.id = cl.session_id
                WHERE ps.visitor_id = ?
                """, id);
        jdbc.update("DELETE FROM play_session WHERE visitor_id = ?", id);
        jdbc.update("DELETE FROM event_log WHERE visitor_id = ?", id);
        jdbc.update("DELETE FROM visitor WHERE id = ?", id);
    }
}
