-- 선택지 없이 자동으로 넘어가는 장면 (예: S2-A, S2-B → 합류 장면 S3)
-- 선택지가 있는 장면, 엔딩 장면은 NULL
ALTER TABLE scene
    ADD COLUMN next_scene_id BIGINT NULL COMMENT '선택지 없이 자동으로 넘어갈 장면' AFTER episode_id,
    ADD CONSTRAINT fk_scene_next_scene FOREIGN KEY (next_scene_id) REFERENCES scene (id);
