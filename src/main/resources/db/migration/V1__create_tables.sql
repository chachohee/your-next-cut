-- 기준: docs/02-design/erd.md (2026-12-01)
-- 시간 컬럼은 DATETIME(6) (Java LocalDateTime과 같은 정밀도)

CREATE TABLE genre (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    code       VARCHAR(30) NOT NULL,
    name       VARCHAR(30) NOT NULL,
    sort_order INT         NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_genre_code (code)
);

CREATE TABLE story (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    title            VARCHAR(100) NOT NULL,
    logline          VARCHAR(255) NOT NULL,
    cover_key        VARCHAR(255) NULL,
    primary_genre_id BIGINT       NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    created_at       DATETIME(6)  NOT NULL,
    updated_at       DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_story_primary_genre FOREIGN KEY (primary_genre_id) REFERENCES genre (id)
);

CREATE TABLE story_genre (
    story_id BIGINT NOT NULL,
    genre_id BIGINT NOT NULL,
    PRIMARY KEY (story_id, genre_id),
    KEY idx_story_genre_genre (genre_id), -- 장르별 작품 목록
    CONSTRAINT fk_story_genre_story FOREIGN KEY (story_id) REFERENCES story (id),
    CONSTRAINT fk_story_genre_genre FOREIGN KEY (genre_id) REFERENCES genre (id)
);

-- start_scene_id FK는 scene을 만든 뒤 아래에서 추가 (episode <-> scene 서로 참조)
CREATE TABLE episode (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    story_id       BIGINT       NOT NULL,
    episode_no     INT          NOT NULL,
    title          VARCHAR(100) NOT NULL,
    start_scene_id BIGINT       NULL, -- 공개 검증에서 필수로 확인
    status         VARCHAR(20)  NOT NULL,
    published_at   DATETIME(6)  NULL,
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_episode_story_no (story_id, episode_no),
    CONSTRAINT fk_episode_story FOREIGN KEY (story_id) REFERENCES story (id)
);

CREATE TABLE scene (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    episode_id       BIGINT       NOT NULL,
    code             VARCHAR(20)  NOT NULL, -- S1, S2-A, E2
    summary          VARCHAR(255) NULL,
    media_key        VARCHAR(255) NULL,     -- 공개 검증(MEDIA_PRESENT)에서 필수로 확인
    media_type       VARCHAR(10)  NULL,     -- IMAGE, VIDEO
    dialogue         JSON         NULL,     -- [{"speaker": "...", "text": "..."}]
    is_ending        BOOLEAN      NOT NULL DEFAULT FALSE,
    ending_title     VARCHAR(100) NULL,
    ending_hint      VARCHAR(255) NULL,
    ending_result    VARCHAR(10)  NULL,     -- CORRECT, PARTIAL, WRONG / 정답 없는 장르는 NULL
    is_hidden_ending BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at       DATETIME(6)  NOT NULL,
    updated_at       DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_scene_episode_code (episode_id, code),
    CONSTRAINT fk_scene_episode FOREIGN KEY (episode_id) REFERENCES episode (id)
);

ALTER TABLE episode
    ADD CONSTRAINT fk_episode_start_scene FOREIGN KEY (start_scene_id) REFERENCES scene (id);

CREATE TABLE choice (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    from_scene_id BIGINT       NOT NULL,
    to_scene_id   BIGINT       NOT NULL,
    choice_key    CHAR(1)      NOT NULL, -- A, B
    label         VARCHAR(100) NOT NULL,
    sort_order    INT          NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_choice_from_sort (from_scene_id, sort_order), -- 장면의 선택지 조회, 그래프 검증
    CONSTRAINT fk_choice_from_scene FOREIGN KEY (from_scene_id) REFERENCES scene (id),
    CONSTRAINT fk_choice_to_scene FOREIGN KEY (to_scene_id) REFERENCES scene (id)
);

CREATE TABLE visitor (
    id                 CHAR(36)     NOT NULL, -- UUID
    first_utm_source   VARCHAR(100) NULL,
    first_utm_medium   VARCHAR(100) NULL,
    first_utm_campaign VARCHAR(100) NULL,
    first_seen_at      DATETIME(6)  NOT NULL,
    PRIMARY KEY (id)
);

CREATE TABLE play_session (
    id               BIGINT      NOT NULL AUTO_INCREMENT,
    visitor_id       CHAR(36)    NOT NULL,
    episode_id       BIGINT      NOT NULL,
    started_at       DATETIME(6) NOT NULL,
    current_scene_id BIGINT      NOT NULL, -- 선택 API에서 "현재 장면의 선택지인지" 확인
    finished_at      DATETIME(6) NULL,
    ending_scene_id  BIGINT      NULL,
    version          INT         NOT NULL DEFAULT 0, -- 낙관적 락 (@Version)
    PRIMARY KEY (id),
    KEY idx_play_session_visitor (visitor_id, episode_id, finished_at), -- 이어보기, 엔딩 도감
    KEY idx_play_session_ending (episode_id, ending_scene_id),          -- 엔딩 분포
    CONSTRAINT fk_play_session_visitor FOREIGN KEY (visitor_id) REFERENCES visitor (id),
    CONSTRAINT fk_play_session_episode FOREIGN KEY (episode_id) REFERENCES episode (id),
    CONSTRAINT fk_play_session_current_scene FOREIGN KEY (current_scene_id) REFERENCES scene (id),
    CONSTRAINT fk_play_session_ending_scene FOREIGN KEY (ending_scene_id) REFERENCES scene (id)
);

-- 추가만 하는 원본 로그
CREATE TABLE choice_log (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    session_id BIGINT      NOT NULL,
    choice_id  BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_choice_log_session (session_id),               -- 내 경로(path)
    KEY idx_choice_log_choice (choice_id, created_at),     -- 기간별 선택 분석
    CONSTRAINT fk_choice_log_session FOREIGN KEY (session_id) REFERENCES play_session (id),
    CONSTRAINT fk_choice_log_choice FOREIGN KEY (choice_id) REFERENCES choice (id)
);

-- 1분마다 choice_log의 새 로그만 더하는 집계 (T-05)
CREATE TABLE choice_stat (
    choice_id  BIGINT      NOT NULL,
    pick_count BIGINT      NOT NULL DEFAULT 0,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (choice_id),
    CONSTRAINT fk_choice_stat_choice FOREIGN KEY (choice_id) REFERENCES choice (id)
);

CREATE TABLE stat_checkpoint (
    name        VARCHAR(50) NOT NULL, -- CHOICE_STAT
    last_log_id BIGINT      NOT NULL DEFAULT 0, -- 여기까지 집계함
    updated_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (name)
);

CREATE TABLE event_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    visitor_id CHAR(36)     NOT NULL,
    event_type VARCHAR(20)  NOT NULL, -- VISIT, START, CHOICE, ENDING
    utm_source VARCHAR(100) NULL,
    payload    JSON         NULL,
    created_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_event_log_type_created (event_type, created_at), -- KPI 집계
    CONSTRAINT fk_event_log_visitor FOREIGN KEY (visitor_id) REFERENCES visitor (id)
);
