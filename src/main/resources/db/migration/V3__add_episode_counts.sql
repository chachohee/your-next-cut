-- 작품 목록·상세의 "선택 N회 · 엔딩 N개"
-- 공개된 회차는 구조(장면·선택지)를 바꿀 수 없으므로, 공개할 때 그래프 검증 결과로 한 번 채우고 조회 때마다 계산하지 않음
ALTER TABLE episode
    ADD COLUMN choice_count INT NULL COMMENT '플레이어당 선택 횟수, 공개 시 채움' AFTER start_scene_id,
    ADD COLUMN ending_count INT NULL COMMENT '엔딩 수, 공개 시 채움' AFTER choice_count;
