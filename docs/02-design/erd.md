# ERD

> 결정 근거: Notion T-02, T-04, T-05, T-10 · API 명세에 맞춰 컬럼 추가 (2026-12-01, [api.md](api.md) 5장)

```mermaid
erDiagram
    STORY ||--o{ EPISODE : has
    STORY ||--o{ STORY_GENRE : tagged
    GENRE ||--o{ STORY_GENRE : tagged
    EPISODE ||--o{ SCENE : has
    EPISODE ||--o{ PLAY_SESSION : played_in
    SCENE ||--o{ CHOICE : "from_scene"
    SCENE ||--o{ CHOICE : "to_scene"
    CHOICE ||--o{ CHOICE_LOG : picked
    CHOICE ||--|| CHOICE_STAT : aggregated
    PLAY_SESSION ||--o{ CHOICE_LOG : records
    VISITOR ||--o{ PLAY_SESSION : starts
    VISITOR ||--o{ EVENT_LOG : emits

    STORY {
        bigint id PK
        varchar title
        varchar logline
        varchar cover_key "S3 key"
        varchar status "DRAFT, PUBLISHED"
        datetime created_at
    }
    GENRE {
        bigint id PK
        varchar code UK "ROMANCE, COMEDY, SLICE_OF_LIFE, ..."
        varchar name "표시 이름"
        int sort_order
    }
    STORY_GENRE {
        bigint story_id PK,FK
        bigint genre_id PK,FK
        boolean is_primary "대표 장르 1개"
    }
    EPISODE {
        bigint id PK
        bigint story_id FK
        int episode_no
        varchar title
        bigint start_scene_id FK
        varchar status
    }
    SCENE {
        bigint id PK
        bigint episode_id FK
        varchar code "S1, S2-A, E2 (회차 안에서 UK)"
        varchar summary "에디터용 한 줄 요약"
        varchar media_key "S3 key"
        varchar media_type "IMAGE, VIDEO"
        json dialogue "대사 여러 줄"
        boolean is_ending
        varchar ending_title "엔딩일 때만"
        varchar ending_hint "도감 힌트"
        varchar ending_result "CORRECT, PARTIAL, WRONG, 정답 없는 장르는 NULL"
        boolean is_hidden_ending
    }
    CHOICE {
        bigint id PK
        bigint from_scene_id FK
        bigint to_scene_id FK
        char choice_key "A, B"
        varchar label
        int sort_order
    }
    VISITOR {
        char id PK "UUID, 비로그인"
        varchar first_utm_source
        varchar first_utm_medium
        varchar first_utm_campaign
        datetime first_seen_at
    }
    PLAY_SESSION {
        bigint id PK
        char visitor_id FK
        bigint episode_id FK
        datetime started_at
        bigint current_scene_id FK "선택 검증용"
        datetime finished_at
        bigint ending_scene_id FK
    }
    CHOICE_LOG {
        bigint id PK
        bigint session_id FK
        bigint choice_id FK
        datetime created_at
    }
    CHOICE_STAT {
        bigint choice_id PK
        bigint pick_count
        datetime updated_at
    }
    EVENT_LOG {
        bigint id PK
        char visitor_id FK
        varchar event_type "VISIT, START, CHOICE, ENDING"
        varchar utm_source
        json payload
        datetime created_at
    }
```

## 설계 메모
- 장르는 enum이 아니라 `genre` 테이블: 관리자 화면에서 배포 없이 장르 추가 (Notion P-11)
- 작품 1개에 장르 여러 개(로맨스+코미디 등) → `story_genre` N:M, 목록 화면용 대표 장르는 `is_primary`
- `choice_log`는 추가만 하는 원본, `choice_stat`은 스케줄러가 1분마다 갱신하는 집계 (T-05)
- `play_session.current_scene_id`: 선택 API에서 "현재 장면의 선택지인지" 바로 확인하려고 둠. 없으면 매번 `choice_log` 마지막 줄을 따라가야 함
- 엔딩 정보(`ending_title`, `ending_hint`, `ending_result`)는 엔딩 장면에만 값이 있어 `scene`에 둠. 엔딩이 장면당 1개라 별도 테이블로 나누지 않음
- 미디어는 URL이 아니라 S3 key(`media_key`)만 저장하고, 응답할 때 CloudFront 주소를 붙임 → CDN 도메인이 바뀌어도 데이터는 그대로
- 인덱스 후보: `choice_log (choice_id, created_at)`, `event_log (event_type, created_at)`, `play_session (visitor_id)`
- 엔딩 도감은 `play_session.ending_scene_id`를 `visitor_id`로 묶어 조회
- 스토리 그래프 검증: 재귀 CTE로 `start_scene_id`에서 도달 가능한 장면 탐색 (T-04)
