package com.yournextcut.stat;

import java.time.LocalDateTime;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * choice_log(원본)의 새 로그만 choice_stat(집계)에 더함 (T-05, ERD "선택 비율 집계").
 * 매번 전체를 다시 세지 않고 stat_checkpoint.last_log_id 다음부터만 읽음
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChoiceStatAggregator {

    static final String CHECKPOINT = "CHOICE_STAT";

    /**
     * 이 시간보다 최근 로그는 이번에 세지 않음.
     * AUTO_INCREMENT id는 커밋 순서와 다를 수 있어서, 늦게 커밋되는 작은 id를 지나쳐 영영 빠뜨리지 않게 여유를 둠
     */
    static final int SAFETY_SECONDS = 5;

    private final NamedParameterJdbcTemplate jdbc;

    /**
     * 한 트랜잭션에서: 체크포인트 잠금 → 범위 계산 → 더하기 → 체크포인트 이동.
     * 서버가 여러 대여도 체크포인트 행을 FOR UPDATE로 잡으므로 같은 로그를 두 번 세지 않음
     *
     * @param now 로그의 created_at과 같은 기준(애플리케이션 시간)으로 비교하려고 밖에서 받음 (DB 서버 시간대와 무관)
     * @return 이번에 반영한 로그 수
     */
    @Transactional
    public long aggregate(LocalDateTime now) {
        Long lastLogId = jdbc.queryForObject(
                "SELECT last_log_id FROM stat_checkpoint WHERE name = :name FOR UPDATE",
                Map.of("name", CHECKPOINT), Long.class);

        Long upToId = jdbc.queryForObject("""
                SELECT MAX(id) FROM choice_log
                WHERE id > :lastLogId AND created_at <= :cutoff
                """,
                Map.of("lastLogId", lastLogId, "cutoff", now.minusSeconds(SAFETY_SECONDS)), Long.class);
        if (upToId == null) {
            return 0;
        }

        Map<String, Object> range = Map.of("lastLogId", lastLogId, "upToId", upToId, "now", now);
        jdbc.update("""
                INSERT INTO choice_stat (choice_id, pick_count, updated_at)
                SELECT n.choice_id, n.picks, :now
                FROM (SELECT choice_id, COUNT(*) AS picks
                      FROM choice_log
                      WHERE id > :lastLogId AND id <= :upToId
                      GROUP BY choice_id) AS n
                ON DUPLICATE KEY UPDATE pick_count = pick_count + n.picks, updated_at = :now
                """, range);
        Long counted = jdbc.queryForObject(
                "SELECT COUNT(*) FROM choice_log WHERE id > :lastLogId AND id <= :upToId", range, Long.class);
        jdbc.update("UPDATE stat_checkpoint SET last_log_id = :upToId, updated_at = :now WHERE name = :name",
                Map.of("upToId", upToId, "now", now, "name", CHECKPOINT));

        log.info("선택 비율 집계: 로그 {}건 반영 (id {} ~ {})", counted, lastLogId + 1, upToId);
        return counted;
    }
}
