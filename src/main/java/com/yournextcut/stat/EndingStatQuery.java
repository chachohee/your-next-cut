package com.yournextcut.stat;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** 엔딩별 도착 수. ending_stat은 스케줄러가 1분마다 다시 세는 집계 테이블이라 직접 SQL로 읽음 (V6) */
@Repository
@RequiredArgsConstructor
public class EndingStatQuery {

    private final NamedParameterJdbcTemplate jdbc;

    /** 회차들의 엔딩 장면 id → 도착 수. 아직 아무도 도착하지 않은 엔딩은 없음(0으로 봄) */
    public Map<Long, Long> reachCounts(Collection<Long> episodeIds) {
        Map<Long, Long> counts = new HashMap<>();
        if (episodeIds.isEmpty()) {
            return counts;
        }
        jdbc.query("SELECT scene_id, reach_count FROM ending_stat WHERE episode_id IN (:ids)",
                Map.of("ids", episodeIds),
                rs -> {
                    counts.put(rs.getLong("scene_id"), rs.getLong("reach_count"));
                });
        return counts;
    }

    /** 마지막으로 다시 센 시각. 이 뒤에 끝난 세션은 아직 들어가 있지 않음 */
    public LocalDateTime lastRecountAt() {
        return jdbc.queryForObject("SELECT updated_at FROM stat_checkpoint WHERE name = :name",
                Map.of("name", EndingStatAggregator.CHECKPOINT), LocalDateTime.class);
    }
}
