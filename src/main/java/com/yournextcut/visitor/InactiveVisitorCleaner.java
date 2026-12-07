package com.yournextcut.visitor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 마지막으로 쓴 날부터 1년이 지난 방문자의 기록을 지움 (개인정보처리방침 2번 "마지막 이용 후 1년", compliance.md 1번).
 * 이어보기·엔딩 도감이 목적이라 1년 쓰지 않은 기기의 기록은 목적이 끝났다고 봄.
 * 선택 비율 합계(choice_stat)는 누가 골랐는지 알 수 없어 남김. 엔딩 도달 비율은 플레이 기록으로 계산하므로 최근 1년 기준이 됨
 *
 * <p>방문자 한 명씩 따로 지움(한 명 = 트랜잭션 하나): 한꺼번에 지우면 잠금이 길어져 플레이 요청을 오래 막음
 */
@Component
@RequiredArgsConstructor
public class InactiveVisitorCleaner {

    static final int BATCH = 500;

    private final JdbcTemplate jdbc;
    private final VisitorErasureService erasure;

    /** @return 지운 방문자 수 */
    public int clean(LocalDateTime now) {
        LocalDateTime cutoff = now.minusYears(1);
        int erased = 0;
        String after = "";
        while (true) {
            // id 순서로 이어서 찾음(keyset): 그사이 다시 쓴 사람(지우지 않음)을 다음 묶음에서 또 찾지 않게
            List<String> ids = jdbc.queryForList(
                    "SELECT v.id FROM visitor v WHERE v.id > ? AND NOT " + VisitorErasureService.ACTIVE_SINCE
                            + " ORDER BY v.id LIMIT ?",
                    String.class, after, cutoff, cutoff, cutoff, cutoff, cutoff, cutoff, BATCH);
            for (String id : ids) {
                if (erasure.eraseIfInactive(UUID.fromString(id), cutoff)) {
                    erased++;
                }
            }
            if (ids.size() < BATCH) {
                return erased;
            }
            after = ids.getLast();
        }
    }
}
