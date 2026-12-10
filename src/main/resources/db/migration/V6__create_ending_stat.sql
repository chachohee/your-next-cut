-- 엔딩 분포 집계 (docs/04-operations 엔딩 분포 튜닝, docs/03-implementation/load-test.md)
-- 엔딩 화면·도감의 %를 요청마다 play_session에서 세지 않고, 스케줄러가 1분마다 다시 센 값을 읽음
-- 선택 비율(choice_stat)과 달리 새 기록만 더하지 않고 매번 전체를 다시 셈:
--   세션은 추가만 되는 로그가 아니라 "끝남"으로 바뀌는 행이고, 내 기록 지우기로 지워지기도 해서

CREATE TABLE ending_stat (
    scene_id    BIGINT      NOT NULL, -- 엔딩 장면
    episode_id  BIGINT      NOT NULL,
    reach_count BIGINT      NOT NULL DEFAULT 0,
    updated_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (scene_id),
    KEY idx_ending_stat_episode (episode_id),
    CONSTRAINT fk_ending_stat_scene FOREIGN KEY (scene_id) REFERENCES scene (id),
    CONSTRAINT fk_ending_stat_episode FOREIGN KEY (episode_id) REFERENCES episode (id)
);

-- 서버가 여러 대일 때 같은 집계를 겹쳐 돌리지 않게 잡는 행 + 마지막으로 다시 센 시각(updated_at)
INSERT INTO stat_checkpoint (name, last_log_id, updated_at) VALUES ('ENDING_STAT', 0, '1970-01-01 00:00:00');
