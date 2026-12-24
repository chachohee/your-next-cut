-- 로봇 방문자 표시 (2026-12-25): 검색·SEO 로봇도 화면을 실행해 방문자를 만듦 → 운영 지표(kpi.md)에서 뺌
-- 방문자를 만들 때 서버가 User-Agent로 판단. User-Agent 자체는 저장하지 않음 (서버 접속 기록에만 3개월)
-- 이 버전 전에 생긴 방문자는 알 수 없어 FALSE (로봇이 섞여 있음)
ALTER TABLE visitor
    ADD COLUMN is_bot BOOLEAN NOT NULL DEFAULT FALSE;
