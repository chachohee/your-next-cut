-- 초기 장르 8개 (docs/01-planning/service-plan.md 5장)
INSERT INTO genre (code, name, sort_order) VALUES
    ('ROMANCE',       '로맨스',        1),
    ('COMEDY',        '코미디',        2),
    ('SLICE_OF_LIFE', '일상',          3),
    ('MYSTERY',       '미스터리·추리', 4),
    ('THRILLER',      '스릴러·호러',   5),
    ('ACTION',        '액션',          6),
    ('FANTASY',       '판타지',        7),
    ('SF',            'SF',            8);

-- 선택 비율 집계 시작점
INSERT INTO stat_checkpoint (name, last_log_id, updated_at) VALUES ('CHOICE_STAT', 0, NOW(6));
