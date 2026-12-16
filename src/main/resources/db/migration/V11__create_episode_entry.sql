-- 이어지는 회차 (Notion P-22): 앞 화의 결말이 다음 화의 시작 장면을 정함

-- 회차 결말(다음 화에 계속). is_ending = TRUE인 장면 중 이 값이 TRUE면 회차 결말, FALSE면 최종 엔딩.
-- 지금까지의 엔딩은 모두 최종 엔딩(공개된 1화짜리 작품은 단편)이라 기본값 FALSE
ALTER TABLE scene
    ADD COLUMN is_episode_end BOOLEAN NOT NULL DEFAULT FALSE AFTER is_hidden_ending;

-- 앞 화 결말 → 다음 화 시작 장면. 결말 하나에 시작 장면 하나, 여러 결말이 같은 시작 장면을 가리켜도 됨
CREATE TABLE episode_entry (
    id                BIGINT      NOT NULL AUTO_INCREMENT,
    episode_id        BIGINT      NOT NULL, -- 다음 화
    prev_end_scene_id BIGINT      NOT NULL, -- 앞 화의 회차 결말
    start_scene_id    BIGINT      NOT NULL, -- 그 결말로 왔을 때 다음 화가 시작할 장면
    created_at        DATETIME(6) NOT NULL,
    updated_at        DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_episode_entry_prev_end (prev_end_scene_id),
    KEY idx_episode_entry_episode (episode_id),
    CONSTRAINT fk_episode_entry_episode FOREIGN KEY (episode_id) REFERENCES episode (id),
    CONSTRAINT fk_episode_entry_prev_end FOREIGN KEY (prev_end_scene_id) REFERENCES scene (id),
    -- 공개 전 다음 화에서 시작 장면을 지우면 연결도 같이 지움 (공개 검증이 빈 연결을 잡음)
    CONSTRAINT fk_episode_entry_start FOREIGN KEY (start_scene_id) REFERENCES scene (id) ON DELETE CASCADE
);

-- 다음 화 세션이 이어받은 앞 화 세션. 기록 지우기·탈퇴로 앞 세션이 지워지면 연결만 끊음
ALTER TABLE play_session
    ADD COLUMN prev_session_id BIGINT NULL AFTER ending_scene_id,
    ADD CONSTRAINT fk_play_session_prev FOREIGN KEY (prev_session_id) REFERENCES play_session (id) ON DELETE SET NULL;
