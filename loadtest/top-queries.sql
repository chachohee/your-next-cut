-- 테스트 동안 DB 시간을 가장 많이 쓴 쿼리 10개 (performance_schema 쿼리별 통계)
-- 총 시간 = 평균 × 횟수. 평균이 짧아도 많이 불리면 위로 올라옴
SELECT LEFT(DIGEST_TEXT, 110)                       AS query,
       COUNT_STAR                                   AS calls,
       ROUND(AVG_TIMER_WAIT / 1e9, 2)               AS avg_ms,
       ROUND(MAX_TIMER_WAIT / 1e9, 2)               AS max_ms,
       ROUND(SUM_TIMER_WAIT / 1e12, 2)              AS total_s,
       SUM_ROWS_EXAMINED                            AS rows_examined,
       SUM_NO_INDEX_USED                            AS no_index
FROM performance_schema.events_statements_summary_by_digest
WHERE SCHEMA_NAME = 'your_next_cut'
  AND DIGEST_TEXT NOT LIKE 'CALL%' -- 통계 초기화 자체는 빼고
ORDER BY SUM_TIMER_WAIT DESC
LIMIT 10;
