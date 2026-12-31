# ERD

> 결정 근거: Notion T-02, T-04, T-05, T-10 · API 명세에 맞춰 컬럼 추가 (2026-12-01, [api.md](api.md) 5장)
> 실제 스키마: [V1__create_tables.sql](../../src/main/resources/db/migration/V1__create_tables.sql) 이후 V2~V7 (컬럼 길이·NULL 여부는 이 파일들이 기준)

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
    SCENE ||--o| ENDING_STAT : "ending reached"
    GENRE ||--o{ STORY : "primary_genre"
    PLAY_SESSION ||--o{ CHOICE_LOG : records
    VISITOR ||--o{ PLAY_SESSION : starts
    VISITOR ||--o{ EVENT_LOG : emits
    VISITOR ||--o| MEMBER : represents
    VISITOR ||--o{ STORY_BOOKMARK : saves
    VISITOR ||--o{ PUSH_SUBSCRIPTION : receives
    STORY ||--o{ STORY_BOOKMARK : saved
    ADMIN_ACCOUNT ||--o{ ADMIN_PERMISSION : granted
    ADMIN_ACCOUNT ||--o{ ADMIN_AUDIT_LOG : acts

    STORY {
        bigint id PK
        varchar title
        varchar logline
        varchar cover_key "S3 key"
        bigint primary_genre_id FK "대표 장르 1개"
        varchar status "DRAFT, PUBLISHED, HIDDEN(작품만, 비공개)"
        datetime featured_at "홈 대표로 지정한 때, null 가능 (V10, 한 번에 한 작품)"
        datetime created_at
        datetime updated_at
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
    }
    EPISODE {
        bigint id PK
        bigint story_id FK
        int episode_no "작품 안에서 UK"
        varchar title
        bigint start_scene_id FK "NULL 허용, 공개 시 필수"
        int choice_count "공개 시 채움 (V3)"
        int ending_count "공개 시 채움 (V3)"
        varchar status "DRAFT, PUBLISHED"
        datetime published_at
        datetime created_at
        datetime updated_at
    }
    SCENE {
        bigint id PK
        bigint episode_id FK
        bigint next_scene_id FK "선택지 없이 자동 진행할 장면 (V4)"
        varchar code "S1, S2-A, E2 (회차 안에서 UK)"
        varchar summary "에디터용 한 줄 요약"
        varchar media_key "S3 key"
        varchar media_type "IMAGE, VIDEO"
        json dialogue "대사 여러 줄 (speaker, text, 줄 그림 mediaKey, 줄 음성 audioKey, 줄 연출 effect)"
        json hotspots "조사 장면 단서 영역 (V9)"
        json scene_lock "조사 장면 자물쇠, 정답 포함 (V9)"
        boolean is_ending
        varchar ending_title "엔딩일 때만"
        varchar ending_hint "도감 힌트"
        varchar ending_result "CORRECT, PARTIAL, WRONG, 정답 없는 장르는 NULL"
        boolean is_hidden_ending
        datetime created_at
        datetime updated_at
    }
    CHOICE {
        bigint id PK
        bigint from_scene_id FK
        bigint to_scene_id FK
        char choice_key "A, B"
        varchar label
        int sort_order
        datetime created_at
        datetime updated_at
    }
    MEMBER {
        bigint id PK
        varchar provider "KAKAO, GOOGLE"
        varchar provider_user_id "카카오 회원번호, 구글 sub"
        char visitor_id FK "대표 방문자, UNIQUE"
        datetime terms_agreed_at
        datetime privacy_agreed_at
        datetime age_confirmed_at "만 14세 이상"
        datetime created_at
        datetime last_login_at
    }
    STORY_BOOKMARK {
        char visitor_id PK "FK"
        bigint story_id PK "FK"
        datetime created_at
    }
    VISITOR {
        char id PK "UUID, 비로그인"
        varchar first_utm_source
        varchar first_utm_medium
        varchar first_utm_campaign
        datetime first_seen_at
        boolean is_bot "만들 때 User-Agent로 판단 (V15)"
    }
    PLAY_SESSION {
        bigint id PK
        char visitor_id FK
        bigint episode_id FK
        datetime started_at
        bigint current_scene_id FK "선택 검증용"
        datetime finished_at
        bigint ending_scene_id FK
        int version "낙관적 락"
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
    ENDING_STAT {
        bigint scene_id PK "엔딩 장면"
        bigint episode_id FK
        bigint reach_count
        datetime updated_at
    }
    STAT_CHECKPOINT {
        varchar name PK "CHOICE_STAT, ENDING_STAT"
        bigint last_log_id "여기까지 집계함 (CHOICE_STAT)"
        datetime updated_at "ENDING_STAT은 마지막으로 다시 센 시각"
    }
    EVENT_LOG {
        bigint id PK
        char visitor_id FK
        varchar event_type "VISIT, START, CHOICE, ENDING"
        varchar utm_source
        json payload
        datetime created_at
    }
    ADMIN_ACCOUNT {
        bigint id PK
        varchar username UK "루트(환경 변수)는 DB에 없음"
        varchar password_hash "BCrypt"
        boolean enabled "지우지 않고 비활성화"
        boolean password_change_required "임시 비밀번호면 true"
        int session_version "비활성화·비밀번호 초기화·변경 때 +1 → 이전 세션 끊김"
        datetime last_login_at
        datetime created_at
        datetime updated_at
    }
    ADMIN_PERMISSION {
        bigint admin_id PK,FK
        varchar permission PK "STORY_EDIT, EPISODE_PUBLISH, GENRE_MANAGE, METRICS_VIEW, MEMBER_VIEW, PUSH_SEND"
    }
    PUSH_SUBSCRIPTION {
        bigint id PK
        char visitor_id FK "로그인하면 대표 방문자로 옮김"
        varchar endpoint "푸시 서비스 주소 (허용한 호스트만)"
        char endpoint_hash UK "SHA-256"
        varchar p256dh "브라우저 공개 키"
        varchar auth "브라우저 인증 비밀"
        boolean notice_enabled
        boolean new_story_enabled "광고성"
        boolean attendance_enabled "광고성, 회원만 받음"
        datetime marketing_agreed_at "광고성 동의 시각, 아니면 NULL"
        datetime created_at
        datetime updated_at
    }
    PUSH_BROADCAST {
        bigint id PK
        varchar kind "NEW_STORY, NOTICE, ATTENDANCE"
        varchar title "실제로 보낸 제목"
        varchar body
        varchar url
        varchar sent_by "관리자 아이디, 자동이면 system"
        int targets
        int sent
        int gone "만료로 지운 구독"
        int failed
        datetime created_at
    }
    ADMIN_AUDIT_LOG {
        bigint id PK
        bigint admin_id "루트·로그인 실패면 NULL"
        varchar actor_username "그때의 아이디 (로그인 시도는 입력한 값)"
        boolean root
        varchar method
        varchar path "대상 id 포함"
        int status
        json request_body "비밀번호는 ***"
        varchar ip
        datetime created_at
    }
```

## 설계 메모

### 구조
- 장르는 enum이 아니라 `genre` 테이블: 관리자 화면에서 배포 없이 장르 추가 (Notion P-11)
- 작품 1개에 장르 여러 개(로맨스+코미디 등)는 `story_genre` N:M 태그로, 대표 장르는 `story.primary_genre_id` FK로 둠. `story_genre.is_primary` 방식은 "대표는 1개"를 DB가 막지 못해서 바꿈. 대표 장르도 `story_genre`에 같이 넣음
- 엔딩 정보(`ending_title`, `ending_hint`, `ending_result`)는 엔딩 장면에만 값이 있어 `scene`에 둠. 엔딩이 장면당 1개라 별도 테이블로 나누지 않음
- 미디어는 URL이 아니라 S3 key(`media_key`)만 저장하고, 응답할 때 CloudFront 주소를 붙임 → CDN 도메인이 바뀌어도 데이터는 그대로
- `episode.start_scene_id`와 `scene.episode_id`가 서로를 가리킴 → 회차를 먼저 만들고 장면을 추가한 뒤 시작 장면을 지정하므로 `start_scene_id`는 NULL 허용, 공개 검증에서 필수로 확인
- `created_at`, `updated_at`은 JPA Auditing으로 채움
- `episode.choice_count`, `ending_count`: 작품 목록·상세의 "선택 N회 · 엔딩 N개". 선택 횟수는 그래프를 따라가야 나오는 값이라 조회 때마다 계산하지 않고, **공개할 때 그래프 검증 결과로 한 번 저장**함. 공개된 회차는 구조를 바꿀 수 없어서(공개 후 수정 규칙) 값이 어긋나지 않음 (V3)

### 플레이
- `scene.next_scene_id`: 선택지 없이 넘어가는 장면(합류 등)의 다음 장면. 플레이어가 고른 게 아니라서 `choice`에 넣지 않음 → 선택 비율·선택 횟수 검증에 섞이지 않음. 이동은 `POST /sessions/{id}/advance` (V4)
- `play_session.current_scene_id`: 선택 API에서 "현재 장면의 선택지인지" 바로 확인하려고 둠. 없으면 매번 `choice_log` 마지막 줄을 따라가야 함. 끝나지 않은 세션을 `current_scene_id`로 묶으면 KPI "선택지별 이탈률"도 바로 나옴
- 같은 세션에 선택 요청이 동시에 두 번 오면(더블 클릭) 둘 다 확인을 통과할 수 있음 → `play_session.version` + JPA `@Version`(낙관적 락)으로 두 번째 요청을 실패시킴
- 엔딩 도감은 `play_session.ending_scene_id`를 `visitor_id`로 묶어 조회
- 엔딩 분포(도감·엔딩 화면의 %): 처음에는 집계 테이블 없이 요청마다 `play_session`을 `GROUP BY`. 부하 테스트에서 요청 1번에 약 4만 행(세션 10만 개일 때)을 읽는 게 보여 **`ending_stat` 집계 테이블**로 바꿈 (V6, [튜닝 기록](../04-operations/2026-12-ending-stat-tuning.md))
  - 스케줄러가 1분마다 엔딩별 도착 수를 **처음부터 다시 셈**. 선택 비율처럼 새 기록만 더하지 않는 이유: 세션은 추가만 되는 로그가 아니라 "끝남"으로 바뀌는 행이고, 내 기록 지우기로 지워지기도 함
  - 겹쳐 돌지 않게 `stat_checkpoint`의 `ENDING_STAT` 행을 `FOR UPDATE`로 잡고, 그 `updated_at`이 마지막으로 다시 센 시각
  - 엔딩 화면은 방금 끝난 내 세션(마지막 집계보다 늦게 끝남)을 1건 더해서 계산

### 선택 비율 집계 (T-05)
- `choice_log`는 추가만 하는 원본, `choice_stat`은 1분마다(`@Scheduled`) 갱신하는 집계
- 매번 전체를 다시 세지 않고 **새로 쌓인 로그만 더함**. `stat_checkpoint.last_log_id`에 어디까지 셌는지 기록
  0. `stat_checkpoint` 행을 `SELECT … FOR UPDATE`로 잠금 → 서버가 여러 대여도 집계가 한 번에 하나씩만 돎
  1. `last_log_id` 다음부터, **5초 이전에 쌓인 로그까지만** 읽어 `choice_id`별로 셈
  2. `INSERT … SELECT … ON DUPLICATE KEY UPDATE pick_count = pick_count + n.picks`로 더함
  3. 읽은 마지막 id로 `last_log_id` 갱신 (0~3을 한 트랜잭션으로)
- 5초 여유를 두는 이유: AUTO_INCREMENT id는 커밋 순서와 다를 수 있음. 늦게 커밋된 작은 id를 이미 지나쳐서 빠뜨리지 않게 함
- "5초 전"은 DB의 `NOW()`가 아니라 애플리케이션 시간으로 계산: `created_at`을 애플리케이션이 넣으므로 같은 기준으로 비교해야 DB 서버 시간대가 달라도 어긋나지 않음
- `FOR UPDATE`가 없으면 두 서버가 같은 `last_log_id`를 읽고 같은 로그를 각자 더함 → 실측 6만 5천 건이 정확히 두 배로 집계됨 ([구현 노트](../03-implementation/choice-stat-aggregation.md))

### 조사 장면 (V9)
- 그림 속 단서(`scene.hotspots`)와 자물쇠(`scene.scene_lock`)를 장면의 JSON 칸으로 둠(대사와 같은 방식, 장면과 같이만 읽어 쿼리 수가 그대로). 내용·이유는 [investigation.md](investigation.md) 4장
- 자물쇠 장면 = 자물쇠가 있는 자동 진행 장면(`next_scene_id`로 이동). 엔딩은 여전히 경로로만 정해지고, 찾은 단서는 서버에 저장하지 않음(브라우저 `localStorage`)
- 정답(`scene_lock.answer`)은 사용자 응답에 넣지 않음

### 회원 (V7, [api.md](api.md) 3.12~3.15)
- **회원 1명 = 대표 방문자 1개** (`member.visitor_id` UNIQUE). 플레이 기록·엔딩 도감은 지금처럼 `visitor`에 묶여 있고, 회원과 기록을 직접 잇지 않음
  - 다른 기기에서 로그인하면 그 기기 방문자의 세션·이벤트를 대표 방문자로 옮기고(`UPDATE … SET visitor_id`, 선택 기록은 세션을 따라감) 빈 방문자를 지움. 그 기기도 대표 UUID를 씀
  - 다른 방법(방문자 여러 개가 회원을 가리키고 조회를 회원 기준으로)은 플레이·도감 쿼리를 모두 바꿔야 해서 고르지 않음. 이 방식은 바뀌는 곳이 로그인 때 합치기 한 곳
  - 합치기의 잠금 순서·격리 수준은 내 기록 지우기와 같음(세션 → 방문자, READ COMMITTED): 그 기기에서 진행 중인 선택·시작 요청과 서로 기다리다 멈추지 않게
- 로그인 식별자만 저장: `UNIQUE (provider, provider_user_id)`. 닉네임·이메일은 받지 않음 (compliance.md 7번)
- 동의 시각 3개(이용약관, 개인정보 수집·이용, 만 14세 이상)는 가입할 때 같이 넣음. 동의 전에는 행을 만들지 않음
- 내 기록 지우기·1년 쓰지 않은 기록 지우기는 대표 방문자를 지울 때 회원도 지움(탈퇴). `last_login_at`도 "쓰는 중" 판단에 넣음

### 보관함 (V8, [api.md](api.md) 3.16·3.17)
- 나중에 볼 작품(`story_bookmark`)은 엔딩 도감과 같이 방문자에 묶음 → 로그인 없이 쓰고, 로그인하면 `VisitorMerger`가 대표 방문자로 옮김(겹치면 하나만), 지우기·탈퇴 때 같이 지움
- 내 플레이 목록은 새 테이블 없이 `play_session`에서 회차마다 가장 최근 세션을 고름 (`idx_play_session_visitor` 사용)
- 담기는 `INSERT … SELECT … ON DUPLICATE KEY UPDATE`: 공개 작품인지 확인과 중복 처리를 한 문장으로. `INSERT IGNORE`는 FK 오류까지 경고로 삼켜서 쓰지 않음

### 관리자 계정 (Notion T-14)
- 루트는 환경 변수라 테이블에 없음. `admin_audit_log.admin_id`는 FK를 걸지 않음(루트·로그인 실패는 NULL, 계정은 지우지 않으므로 끊긴 참조가 생기지 않음). 아이디가 바뀌지 않아 `actor_username`으로도 찾을 수 있음
- 이력은 추가만 하고 수정·삭제 API가 없음. 오래된 기록은 1년에 한 번 S3로 옮기고 지움, S3에서 5년 뒤 자동 삭제 ([api.md](api.md) 4.0-4)

- 2단계 인증(V17): `admin_two_factor`(행이 있으면 켜진 것, 암호화한 비밀값, 마지막으로 쓴 30초 칸)와 `admin_recovery_code`(해시, 쓴 시각). 루트가 `admin_account`에 없어서 `admin_id` 대신 `username`으로 묶음 (아이디는 바뀌지 않음)

### 공개 후 수정 규칙
- 회차가 공개(PUBLISHED)되면 **문구와 미디어만 수정** 가능: 대사, 선택지 문구, 장면 요약, 엔딩 제목·힌트, 미디어
- 장면·선택지 추가/삭제, 선택지 연결 대상(`to_scene_id`)·순서 변경, 시작 장면 변경, 장면 번호·자동 진행·엔딩 여부·판정·숨김 변경은 막음 (API 409 `EPISODE_PUBLISHED`, [api.md](api.md) 4.1 표)
- 이유: 이미 쌓인 `choice_log`와 통계가 실제로 있었던 그래프와 어긋나지 않게. 구조를 바꾸려면 새 회차로 만듦

### 이어지는 회차 (Notion P-22, V11, 2026-12-16 구현)
새 작품부터 앞 화의 결말이 다음 화의 시작 장면을 정함. 지금 공개된 1화짜리 6편은 단편으로 둠
- **회차 끝 장면을 두 종류로**: `scene.is_episode_end` (BOOLEAN, 기본 FALSE). `is_ending = TRUE`인 장면 중 이 값이 TRUE면 **회차 결말**(다음 화에 계속), FALSE면 **최종 엔딩**. 처음 설계의 `end_type` 칸 대신 플래그 하나를 더함 → `is_ending`을 쓰는 기존 코드(플레이 종료·검증·엔딩 분포)를 그대로 두고, 기존 엔딩은 모두 최종 엔딩(기본값)이라 데이터를 옮길 필요가 없음
- **`episode_entry`** (새 테이블): 앞 화 결말 → 다음 화 시작 장면
  ```
  episode_id          bigint FK  다음 화
  prev_end_scene_id   bigint FK  앞 화의 결말 장면, UNIQUE (결말 하나에 시작 장면 하나)
  start_scene_id      bigint FK  그 결말로 왔을 때 다음 화가 시작할 장면
  ```
  - 여러 결말이 같은 시작 장면을 가리켜도 됨(합류, 분량 조절)
  - `start_scene_id`는 `ON DELETE CASCADE`: 공개 전 다음 화에서 그 장면을 지우면 연결도 지워지고 공개 검증이 빈 연결을 잡음. 앞 화 결말 장면을 지울 때는 서비스가 연결을 먼저 지움
- **`play_session.prev_session_id`** (FK, NULL 허용, `ON DELETE SET NULL`): 다음 화 세션이 이어받은 앞 화 세션. 시작 장면은 서버가 정함 — 그 방문자가 **가장 최근에 끝낸** 앞 화 세션(`finished_at` 최신)의 결말로 `episode_entry`를 찾음. 앞 화를 끝내지 않았거나 최종 엔딩으로 끝냈으면 시작을 막음 (api.md 3.7)
- **공개 전 검증 추가** (`ENTRIES_CONNECTED`, api.md 4.2): 2화부터 앞 화가 공개돼 있고, 앞 화의 회차 결말이 1개 이상이고, 모두 `episode_entry`가 있어야 함. 도달·선택 횟수 검사는 연결된 시작 장면들에서 같이 출발
- **엔딩 도감**: 최종 엔딩만. 회차 결말을 "N화 결말"로 따로 보여 줄지는 [ ]. 엔딩 화면의 분포(`ending_stat`)는 두 종류 모두 셈
- **내 기록 지우기·탈퇴·1년 정리**: 방문자의 세션을 한 번에 지우면 `prev_session_id`는 DB가 NULL로 바꿈(`ON DELETE SET NULL`) → 지우는 순서를 따로 정하지 않음. 로그인 합치기는 `visitor_id`만 바꿔 연결이 그대로 (테스트: `EpisodeContinuationApiTest`)

### 포인트 (V12, F-13, 2026-12-16)
출석·쿠폰·충전 보너스로 무상 지급하고 회차 구매에 씀. **회원만** (`member_id`)
- **`point_account`**: 회원별 잔액 `balance` (CHECK `balance >= 0`). 원장 합계와 항상 같음. 화면·사용 때 원장을 다 더하지 않고 바로 읽으려고 둠
- **`point_ledger`** (추가만 함): `reason`(ATTENDANCE·COUPON·CHARGE_BONUS / EPISODE_PURCHASE / EXPIRED), `amount`(적립 +, 사용·소멸 -, CHECK `amount <> 0`), `balance_after`, 적립 줄만 `remaining`(아직 안 쓴 양)·`expires_at`(NULL이면 소멸 없음), `ref_key`
- **한 번만**: UNIQUE `(member_id, ref_key)`. 같은 일(예: `ATTENDANCE:2026-12-16`, 구매 주문)로 두 번 적립·사용되지 않게 if문이 아니라 DB가 막음
- **잠금**: 적립·사용·소멸 모두 `point_account` 행을 `FOR UPDATE`로 잡고 원장 추가 + 잔액 갱신 → 한 회원의 요청이 동시에 와도 차례로 (`PointConcurrencyTest`: 70씩 8번 동시 사용 → 1번만 성공, 잠금을 빼면 실패하는 것도 확인)
- **어떤 적립부터 쓰나**: 소멸 시각이 가까운 적립부터, 소멸 없는 적립은 맨 나중, 같으면 먼저 받은 것부터 (`remaining`을 줄임). 쓰기 전에 지난 적립을 먼저 소멸시켜 지난 포인트를 쓰지 못하게 함
- **소멸**: 매일 0시 10분(`PointExpiryScheduler`) 회원마다 지난 적립의 `remaining`을 `EXPIRED` 줄로 남기고 0으로. 소멸 줄의 `ref_key`는 `EXPIRED:{적립 id}` → 두 번 돌아도 한 번만. **유효기간은 아직 정하지 않음** [ ] → 지금은 모든 적립이 소멸 없음
- **탈퇴·1년 정리**: 회원을 지울 때 원장·잔액을 먼저 지움 (`VisitorErasureService`). 무상 지급이라 환불 없음 (compliance.md 3번)
- 포인트로 연 회차는 취소가 없음(2026-12-31). 돈으로 결제하게 되면 취소 때 어느 적립에서 얼마를 썼는지 남길지 [ ]
- 원장은 잠금·조건부 갱신을 SQL로 그대로 보이려고 JPA 엔티티 없이 `JdbcTemplate`로 다룸 (`choice_stat`과 같은 방식)

### 출석 (V13, F-17, 2026-12-16)
- **`attendance`**: `(member_id, attend_date)` PK, `streak`(그날까지 연속 일수), `reward`(그날 받은 포인트, 아니면 0)
- 하루 한 번은 PK가 막음 (동시에 눌러도 1번만, security.md 7번)
- 연속 일수는 저장해 둠: 어제 줄의 `streak + 1`, 없으면 1. 매번 지난 출석을 거슬러 세지 않아도 됨
- 보상(연속 7·14·21·28일째에 100·120·140·160P, 28일 주기)은 `AttendanceRule`. 포인트는 같은 트랜잭션에서 원장에 `ATTENDANCE:{날짜}`로 적립 → 출석만 되고 포인트가 빠지는 일이 없음
- 탈퇴·1년 정리 때 같이 지움

### 회차 열기 (V16, F-16의 포인트 부분, 2026-12-31)
- **`episode_purchase`**: `(member_id, episode_id)` PK, `price`(열 때 쓴 포인트, CHECK `price > 0`), `created_at`
- 한 번만은 PK가 막음. 잔액 행을 먼저 잠그고 → 기록 추가 → 포인트 사용, 모두 한 트랜잭션
- 트랜잭션은 **READ COMMITTED**: 회차·회원을 먼저 읽은 뒤 잔액을 잠그므로, 기본 격리 수준이면 기다리는 동안 바뀐 잔액 대신 옛 잔액으로 계산함 (`EpisodePurchaseConcurrencyTest`, 기본으로 바꾸면 실패하는 것도 확인)
- 회원에 묶여 로그인 합치기와 관계없음. 탈퇴·1년 정리 때 같이 지움

### 알림 (V14, 2026-12-24, [web-push.md](web-push.md))
- **`push_subscription`**: 알림을 켠 브라우저 하나 = 한 줄. 방문자에 묶어 로그인 때 대표 방문자로 옮기고(`VisitorMerger`), 기록 지우기·탈퇴·1년 정리·로그아웃 때 지움
- 주소(`endpoint`)가 수백 자라 유니크는 `endpoint_hash`(SHA-256)로. 같은 주소가 다른 방문자로 오면 그 줄을 옮김 (`INSERT ... ON DUPLICATE KEY UPDATE`)
- 푸시 서비스가 404·410을 주면 그 줄을 지움 (브라우저가 구독을 끝냄)
- **`push_broadcast`**: 보낸 알림 한 번 = 한 줄. 서버가 붙인 `(광고)`까지 실제 문구와 결과 수 (관리자 화면 최근 목록)

### 인덱스·제약
| 테이블 | 인덱스 | 쓰는 곳 |
|---|---|---|
| `scene` | UNIQUE `(episode_id, code)` | 장면 번호 중복 방지 |
| `episode` | UNIQUE `(story_id, episode_no)` | 회차 번호 중복 방지 |
| `choice` | `(from_scene_id, sort_order)` | 장면의 선택지 조회, 그래프 검증 |
| `play_session` | `(visitor_id, episode_id, finished_at)` | 이어보기, 엔딩 도감 |
| `play_session` | `(episode_id, ending_scene_id)` | 엔딩 분포 다시 세기 (1분마다, V6 전에는 요청마다) |
| `play_session` | `(started_at, episode_id)` | 홈 HOT: 최근 7일 작품별 플레이한 사람 수 (V10) |
| `episode_entry` | UNIQUE `(prev_end_scene_id)` | 앞 화 결말 하나에 시작 장면 하나, 다음 화 시작 때 결말로 찾기 (V11) |
| `episode_entry` | `(episode_id)` | 관리자 연결 화면·공개 검증 (V11) |
| `point_ledger` | UNIQUE `(member_id, ref_key)` | 같은 일로 두 번 적립·사용 방지 (V12) |
| `point_ledger` | `(member_id, id)` | 내 내역 최신순, 쓸 적립 찾기 (V12) |
| `point_ledger` | `(expires_at)` | 매일 소멸 대상 찾기 (V12) |
| `ending_stat` | `(episode_id)` | 회차의 엔딩 분포 읽기 |
| `choice_log` | `(session_id)` | 내 경로(path) |
| `choice_log` | `(choice_id, created_at)` | 기간별 선택 분석 |
| `event_log` | `(event_type, created_at)` | KPI 집계 |
| `admin_account` | UNIQUE `(username)` | 아이디 중복 방지 |
| `push_subscription` | UNIQUE `(endpoint_hash)` | 브라우저 하나에 한 줄, 같은 주소면 덮어씀 (V14) |
| `push_subscription` | `(visitor_id)` | FK, 지우기·합치기·출석 리마인더 대상 찾기 (V14) |
| `member` | UNIQUE `(provider, provider_user_id)` | 로그인 식별자로 회원 찾기, 중복 가입 방지 |
| `member` | UNIQUE `(visitor_id)` | 대표 방문자 하나에 회원 하나, 내 계정 조회 |
| `story_bookmark` | PK `(visitor_id, story_id)` | 같은 작품은 한 번만, 내 보관함 조회 |
| `story_bookmark` | `(story_id)` | FK |
| `admin_two_factor` | PK `(username)` + `UPDATE … WHERE last_used_step < ?` | 같은 숫자를 한 번만 |
| `admin_recovery_code` | PK `(username, code_hash)` + `UPDATE … WHERE used_at IS NULL` | 복구 코드를 한 번만 |
| `admin_audit_log` | `(actor_username, id)` | 관리자별 이력 (최신순 페이지) |

### 그래프 검증
- 재귀 CTE로 `start_scene_id`에서 도달 가능한 장면 탐색과 경로별 선택 횟수 계산 (T-04). 간선은 `choice` + `scene.next_scene_id`. 규칙은 [api.md](api.md) 4.2
- 공개와 구조 편집은 `episode` 행을 `FOR UPDATE`로 잠가 순서대로 처리
