# API 명세

| Method | Path | 설명 |
|---|---|---|
| POST | `/api/visitors` | 익명 방문자 발급 (UTM 포함) |
| POST | `/api/episodes/{id}/sessions` | 플레이 시작 |
| GET | `/api/scenes/{id}` | 장면 + 선택지 조회 |
| POST | `/api/sessions/{id}/choices` | 선택 기록 → 다음 장면 + 선택 비율 반환 |
| GET | `/api/visitors/{id}/endings` | 엔딩 도감 |
| — | `/api/admin/**` | 관리자 스토리 에디터 |

> 요청·응답 예시는 구현하면서 채웁니다.
