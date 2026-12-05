package com.yournextcut.stat;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** 선택지별 누적 선택 수. choice_stat은 스케줄러가 1분마다 채우는 집계 테이블이라 직접 SQL로 읽음 (T-05) */
@Repository
@RequiredArgsConstructor
public class ChoiceStatQuery {

    private final NamedParameterJdbcTemplate jdbc;

    public Map<Long, Long> pickCounts(Collection<Long> choiceIds) {
        Map<Long, Long> counts = new HashMap<>();
        if (choiceIds.isEmpty()) {
            return counts;
        }
        jdbc.query("SELECT choice_id, pick_count FROM choice_stat WHERE choice_id IN (:ids)",
                Map.of("ids", choiceIds),
                rs -> {
                    counts.put(rs.getLong("choice_id"), rs.getLong("pick_count"));
                });
        return counts;
    }
}
