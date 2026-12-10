-- 부하 테스트 전에 "세션 @n개가 이미 쌓인 상태"를 만듦 (seed.py --history N 이 @n을 정해서 실행)
-- 목적: 엔딩 분포(play_session을 바로 셈)·엔딩 도감·이어보기 쿼리가 데이터가 쌓였을 때도 빠른지 보기
-- 경로가 실제 그래프와 맞을 필요는 없음 (지난 세션의 경로는 다시 읽지 않음). 분포만 그럴듯하게
--   - 방문자 1명당 세션 1개, 두 작품에 반씩
--   - 80%는 엔딩까지(엔딩 4개에 고르게), 20%는 중간에 멈춤
--   - 끝난 세션마다 선택 기록 3개
-- 이벤트 기록(event_log)은 넣지 않음: API는 이벤트를 추가만 하고 읽지 않음 (KPI 집계는 따로)

SET SESSION cte_max_recursion_depth = 10000000;

CREATE TEMPORARY TABLE seq (n INT NOT NULL PRIMARY KEY);
INSERT INTO seq (n)
WITH RECURSIVE s (n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM s WHERE n < @n)
SELECT n FROM s;

CREATE TEMPORARY TABLE ep AS
SELECT ROW_NUMBER() OVER (ORDER BY id) - 1 AS idx, id AS episode_id, start_scene_id FROM episode WHERE status = 'PUBLISHED';

CREATE TEMPORARY TABLE ending AS
SELECT episode_id, ROW_NUMBER() OVER (PARTITION BY episode_id ORDER BY code) - 1 AS idx, id AS scene_id
FROM scene WHERE is_ending;

CREATE TEMPORARY TABLE ep_choice AS
SELECT s.episode_id, ROW_NUMBER() OVER (PARTITION BY s.episode_id ORDER BY c.id) - 1 AS idx, c.id AS choice_id
FROM choice c JOIN scene s ON s.id = c.from_scene_id;

-- 임시 테이블은 한 쿼리에서 두 번 읽을 수 없어(MySQL 제약) 개수를 따로 둠
CREATE TEMPORARY TABLE ep_choice_count AS SELECT episode_id, COUNT(*) AS cnt FROM ep_choice GROUP BY episode_id;

INSERT INTO visitor (id, first_utm_source, first_utm_medium, first_utm_campaign, first_seen_at)
SELECT CONCAT('00000000-0000-4000-8000-', LPAD(n, 12, '0')), 'instagram', 'reel', 'loadtest-history',
       NOW(6) - INTERVAL n SECOND
FROM seq;

INSERT INTO play_session (visitor_id, episode_id, started_at, current_scene_id, finished_at, ending_scene_id)
SELECT CONCAT('00000000-0000-4000-8000-', LPAD(seq.n, 12, '0')), ep.episode_id, NOW(6) - INTERVAL seq.n SECOND,
       IF(seq.n % 5 = 0, ep.start_scene_id, ending.scene_id),
       IF(seq.n % 5 = 0, NULL, NOW(6) - INTERVAL seq.n SECOND + INTERVAL 5 MINUTE),
       IF(seq.n % 5 = 0, NULL, ending.scene_id)
FROM seq
JOIN ep ON ep.idx = seq.n % 2
JOIN ending ON ending.episode_id = ep.episode_id AND ending.idx = (seq.n DIV 2) % 4;

INSERT INTO choice_log (session_id, choice_id, created_at)
SELECT ps.id, ep_choice.choice_id, ps.started_at + INTERVAL k.k MINUTE
FROM play_session ps
JOIN (SELECT 0 AS k UNION ALL SELECT 1 UNION ALL SELECT 2) k
JOIN ep_choice_count cc ON cc.episode_id = ps.episode_id
JOIN ep_choice ON ep_choice.episode_id = ps.episode_id AND ep_choice.idx = (ps.id + k.k) % cc.cnt
WHERE ps.finished_at IS NOT NULL AND ps.visitor_id LIKE '00000000-0000-4000-8000-%';

-- 집계를 미리 맞춰 둠: 테스트 첫 1분에 30만 건 집계가 끼어들지 않게 (집계 자체의 시간은 따로 잼)
INSERT INTO choice_stat (choice_id, pick_count, updated_at)
SELECT choice_id, COUNT(*), NOW(6) FROM choice_log GROUP BY choice_id
ON DUPLICATE KEY UPDATE pick_count = VALUES(pick_count), updated_at = VALUES(updated_at);
UPDATE stat_checkpoint SET last_log_id = (SELECT MAX(id) FROM choice_log), updated_at = NOW(6) WHERE name = 'CHOICE_STAT';

SELECT (SELECT COUNT(*) FROM visitor) AS visitors, (SELECT COUNT(*) FROM play_session) AS sessions,
       (SELECT COUNT(*) FROM choice_log) AS choice_logs;
