package com.yournextcut.stat;

import java.time.LocalDateTime;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 엔딩 분포를 play_session에서 다시 세어 ending_stat에 씀 (V6).
 * 요청마다 회차의 끝난 세션을 전부 세던 것을 1분에 한 번으로 줄임 (부하 테스트에서 요청 1번에 약 4만 행)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EndingStatAggregator {

    static final String CHECKPOINT = "ENDING_STAT";

    private final NamedParameterJdbcTemplate jdbc;

    /**
     * 한 트랜잭션에서: 체크포인트 잠금 → 엔딩별로 다시 셈 → 이번에 안 나온 엔딩(모두 지워짐)은 0 → 시각 기록.
     * 서버가 여러 대여도 체크포인트 행을 FOR UPDATE로 잡아 겹쳐 돌지 않음 (다시 세는 방식이라 겹쳐도 값은 같지만 일을 두 번 하지 않게)
     *
     * @param now 세션의 finished_at과 같은 기준(애플리케이션 시간). 엔딩 화면이 "내 기록이 이미 들어갔는지" 이 시각과 비교함
     * @return 이번에 센 엔딩 도착 수
     */
    @Transactional
    public long recount(LocalDateTime now) {
        jdbc.queryForObject("SELECT name FROM stat_checkpoint WHERE name = :name FOR UPDATE",
                Map.of("name", CHECKPOINT), String.class);

        Map<String, Object> params = Map.of("now", now, "name", CHECKPOINT);
        jdbc.update("""
                INSERT INTO ending_stat (scene_id, episode_id, reach_count, updated_at)
                SELECT n.ending_scene_id, n.episode_id, n.reached, :now
                FROM (SELECT ending_scene_id, episode_id, COUNT(*) AS reached
                      FROM play_session
                      WHERE ending_scene_id IS NOT NULL
                      GROUP BY episode_id, ending_scene_id) AS n
                ON DUPLICATE KEY UPDATE reach_count = n.reached, updated_at = :now
                """, params);
        jdbc.update("UPDATE ending_stat SET reach_count = 0, updated_at = :now WHERE updated_at < :now", params);
        jdbc.update("UPDATE stat_checkpoint SET updated_at = :now WHERE name = :name", params);

        Long total = jdbc.queryForObject("SELECT COALESCE(SUM(reach_count), 0) FROM ending_stat", Map.of(), Long.class);
        log.info("엔딩 분포 집계: 엔딩 도착 {}건", total);
        return total;
    }
}
