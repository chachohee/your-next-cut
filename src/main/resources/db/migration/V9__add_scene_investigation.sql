-- 조사 장면 (docs/02-design/investigation.md): 그림 속 단서와 자물쇠.
-- 대사(dialogue)처럼 장면에 딸린 값이고 장면과 같이만 읽어서 JSON 칸으로 둠 → 플레이·그래프 조회의 쿼리 수가 그대로
-- scene_lock.answer(정답)는 사용자 응답에 넣지 않음
ALTER TABLE scene
    ADD COLUMN hotspots   JSON NULL AFTER dialogue,
    ADD COLUMN scene_lock JSON NULL AFTER hotspots;
