-- 홈 대표 작품: 관리자가 고른 작품이 홈 맨 위 큰 카드에 나옴. 한 번에 하나 (지정할 때 다른 작품 값을 지움)
ALTER TABLE story
    ADD COLUMN featured_at DATETIME(6) NULL AFTER status;

-- HOT 표시: 최근 7일 플레이한 사람 수를 작품별로 셈 (started_at 범위로 먼저 거름)
CREATE INDEX idx_play_session_started ON play_session (started_at, episode_id);
