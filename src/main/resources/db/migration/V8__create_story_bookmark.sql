-- 보관함 "나중에 볼 작품" (api.md 3.16). 엔딩 도감처럼 방문자에 묶음: 로그인하지 않아도 쓰고, 로그인하면 대표 방문자로 합침(VisitorMerger),
-- 내 기록 지우기·탈퇴·1년 삭제 때 같이 지움(VisitorErasureService)
CREATE TABLE story_bookmark (
    visitor_id CHAR(36)    NOT NULL,
    story_id   BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (visitor_id, story_id),                       -- 같은 작품은 한 번만, 내 보관함 조회
    KEY idx_story_bookmark_story (story_id),                  -- FK
    CONSTRAINT fk_story_bookmark_visitor FOREIGN KEY (visitor_id) REFERENCES visitor (id),
    CONSTRAINT fk_story_bookmark_story FOREIGN KEY (story_id) REFERENCES story (id)
);
