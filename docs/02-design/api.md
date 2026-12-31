# API 명세

> 기준: [와이어프레임 v0.1](wireframe.md)의 화면 8개, [ERD](erd.md). 결정 근거: Notion T-02, T-04, T-05, T-10

## 1. 공통 규칙

| 항목 | 규칙 |
|---|---|
| Base URL | `/api` (사용자), `/api/admin` (관리자) |
| 형식 | JSON, UTF-8, 날짜는 ISO-8601 (`2026-12-01T10:00:00+09:00`) |
| 방문자 식별 | 헤더 `X-Visitor-Id: <UUID>`. 처음 접속할 때 `POST /api/visitors`로 발급받아 브라우저 `localStorage`에 저장 |
| 관리자 인증 | Spring Security 세션 로그인. 루트는 환경 변수, 그 아래 관리자는 DB 계정 + 권한 (4.0-3) |
| 회원 로그인 | 카카오·구글 OAuth2 (3.12~3.15). 회원 1명 = 대표 방문자 1개: 로그인하면 이 기기도 대표 방문자 UUID를 `X-Visitor-Id`로 씀. 세션은 카카오·구글을 다녀오는 동안만 씀 |
| 에러 | RFC 9457 `ProblemDetail` 형식 (Spring 6부터 기본 지원) + `code` 필드 |
| 목록 | 1차 출시 작품이 2개라 페이지네이션 없음. 작품이 늘면 `?page=&size=` 추가 |

**방문자 식별을 쿠키가 아니라 헤더로 한 이유**: 쿠키는 브라우저가 자동으로 보내므로, 쿠키로 식별하면 다른 사이트가 몰래 보낸 요청에도 방문자가 붙어 CSRF 방어가 필요합니다. 헤더는 우리 프론트 코드만 넣을 수 있어 그럴 일이 없습니다. 서버가 만든 추측할 수 없는 UUID라 세션 ID처럼 쓰고, 헤더로 충분합니다. 회원이 생긴 뒤에도 같음(3.12: 로그인 = 다른 기기에서 대표 UUID를 되찾는 방법). (처음에는 프론트와 API의 도메인이 달라서였지만, 배포를 도메인 하나로 정한 뒤에도(T-13) 이 이유로 유지)

### 에러 응답 예시

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "이 선택지는 현재 장면에서 고를 수 없습니다.",
  "code": "CHOICE_NOT_IN_CURRENT_SCENE"
}
```

`type`은 기본값(`about:blank`)이라 Spring 7이 응답에서 생략합니다.

| code | status | 상황 |
|---|---|---|
| `INVALID_REQUEST` | 400 등 | 요청 값 검증 실패(`detail`에 필드별 이유), 잘못된 JSON. 없는 경로(404)·지원하지 않는 메서드(405) 같은 Spring MVC 기본 예외도 이 code |
| `SCENE_NOT_IN_EPISODE` | 400 | 관리자: 다른 회차의 장면을 연결하려 함 |
| `VISITOR_NOT_FOUND` | 401 | `X-Visitor-Id`가 없거나 등록되지 않음 → 프론트가 재발급 |
| `ADMIN_UNAUTHORIZED` | 401 | 관리자 로그인 없이 `/api/admin/**` 호출 |
| `ADMIN_LOGIN_FAILED` | 401 | 아이디 또는 비밀번호가 틀림 (어느 쪽인지 알려주지 않음) |
| `ADMIN_TWO_FACTOR_CODE_INVALID` | 401 | 관리자 2단계 인증: 숫자·복구 코드가 틀렸거나 이미 씀 (어느 쪽인지 알려주지 않음, 4.0-7) |
| `CSRF_TOKEN_INVALID` | 403 | 관리자 API의 POST·PATCH·DELETE에 CSRF 토큰이 없거나 틀림 → `GET /api/admin/csrf`로 다시 받음 |
| `ACCESS_DENIED` | 403 | 권한 없음. 관리자: 그 기능의 권한이 없거나 루트 전용 API (4.0-3) |
| `PASSWORD_CHANGE_REQUIRED` | 403 | 관리자: 임시 비밀번호로 로그인함 → 비밀번호를 바꾸기 전에는 `/me`, `/me/password`, `/csrf`, `/logout`만 됨 |
| `ADMIN_PASSWORD_INVALID` | 400 | 관리자: 현재 비밀번호가 틀림, 새 비밀번호가 규칙에 맞지 않음 |
| `MEDIA_TYPE_NOT_ALLOWED` / `MEDIA_TOO_LARGE` | 400 | 관리자 업로드: 허용하지 않는 형식(표지에 영상 포함), 한도를 넘는 크기 (4.3) |
| `ADMIN_TWO_FACTOR_NOT_CONFIGURED` | 503 | 서버에 `ADMIN_TWO_FACTOR_KEY`가 없음. 켤 수 없고, 이미 켠 계정은 앱의 숫자로 로그인할 수 없음 |
| `STORAGE_NOT_CONFIGURED` | 503 | 관리자 업로드: 파일 저장소가 설정되지 않은 서버 (로컬 개발) |
| `SOCIAL_UNLINK_FAILED` | 503 | 탈퇴(3.11): 카카오 연결 끊기 실패 또는 서버에 카카오 어드민 키 없음. 아무것도 지우지 않음 → 잠시 뒤 다시 시도 |
| `STORY_NOT_FOUND` / `EPISODE_NOT_FOUND` | 404 | 없거나 공개 전(DRAFT). 관리자 API에서는 DRAFT도 보이므로 없을 때만 |
| `GENRE_NOT_FOUND` / `SCENE_NOT_FOUND` / `CHOICE_NOT_FOUND` / `ADMIN_ACCOUNT_NOT_FOUND` | 404 | 관리자: 없는 장르·장면·선택지·관리자 계정 |
| `MEMBER_NOT_FOUND` | 404 | 관리자 회원 조회: 없는(탈퇴해 지워진) 회원번호 (4.0-5) |
| `PUSH_ENDPOINT_INVALID` | 400 | 3.21 알림 구독: 알려진 푸시 서비스의 https 주소가 아니거나 브라우저 키 형식이 틀림 (SSRF 막기) |
| `PUSH_MARKETING_CONSENT_REQUIRED` | 400 | 3.21 알림 구독: 광고성(새 작품·출석)을 켜면서 `agreeMarketing`이 false |
| `PUSH_SUBSCRIPTION_NOT_FOUND` | 404 | 3.21 알림 설정 조회: 이 방문자의 구독이 아님(없음) |
| `PUSH_NOT_CONFIGURED` | 404 | 3.21 공개 키·4.0-6 보내기: 서버에 VAPID 키가 없어 알림 기능이 꺼짐 |
| `PUSH_QUIET_HOURS` | 409 | 4.0-6 보내기: 광고성 알림을 밤 9시~아침 8시(한국 시간)에 보내려 함 |
| `SESSION_NOT_OWNED` | 403 | 다른 방문자의 세션 |
| `MEMBER_LOGIN_REQUIRED` | 401 | 회원만 쓰는 API(3.19 내 포인트): 지금 방문자가 회원의 대표 방문자가 아님 |
| `POINT_INSUFFICIENT` | 400 | 포인트 사용: 잔액보다 많이 씀(소멸 시각이 지난 포인트는 빼고 셈). 아무것도 바뀌지 않음 (3.22 회차 열기) |
| `ALREADY_ATTENDED` | 409 | 3.20 출석: 오늘(한국 시간) 이미 출석함. 동시에 여러 번 눌러도 1번만 (PK) |
| `POINT_ALREADY_USED` | 409 | 포인트 사용: 같은 구매로 두 번 씀 (원장 UNIQUE `member_id, ref_key`) |
| `PREVIOUS_EPISODE_NOT_FINISHED` | 409 | 플레이 시작(3.7): 2화부터는 앞 화를 이 회차로 이어지는 결말(회차 결말)로 끝내야 시작 (P-22) |
| `EPISODE_NOT_PURCHASED` | 403 | 플레이 시작(3.7): 유료 회차(3화부터)를 포인트로 열지 않음 (3.22) |
| `EPISODE_ALREADY_PURCHASED` | 409 | 3.22 회차 열기: 이미 연 회차. 동시에 여러 번 눌러도 한 번만 (PK) |
| `MEMBER_REAUTH_REQUIRED` | 401 | 3.22 회차 열기: 회원이지만 이 브라우저의 로그인 세션이 없거나 끝남(30분) → 다시 로그인 |
| `SESSION_NOT_FOUND` | 404 | 없는 세션 |
| `PROVIDER_NOT_FOUND` | 404 | 회원 로그인: 지원하지 않는 로그인 수단 (카카오·구글만) |
| `LOGIN_NOT_PENDING` | 409 | 회원 로그인: 카카오·구글을 거치지 않았거나, 결과를 이미 읽었거나, 세션이 만료됨(30분) → 다시 로그인 |
| `SESSION_FINISHED` | 409 | 이미 엔딩에 도달한 세션에 선택 |
| `CHOICE_NOT_IN_CURRENT_SCENE` | 400 | 현재 장면의 선택지가 아님 (건너뛰기·중복 요청 방지) |
| `SCENE_NOT_AUTO_ADVANCE` | 400 | 선택지가 있는 장면에서 자동 진행(3.9-1)을 요청함 |
| `SCENE_LOCKED` | 400 | 자물쇠가 있는 장면에서 자동 진행을 요청함 → 정답(3.9-2)으로만 넘어감 |
| `SCENE_NOT_LOCKED` | 400 | 자물쇠가 없는 장면에 정답을 보냄 |
| `GRAPH_INVALID` | 409 | 검증을 통과하지 못한 회차를 공개하려 함 |
| `EPISODE_PUBLISHED` | 409 | 공개된 회차의 구조(장면·선택지 추가/삭제, 연결 변경)를 바꾸려 함 |
| `STORY_STATUS_CONFLICT` | 409 | 공개(PUBLISHED)가 아닌 작품을 비공개로·홈 대표로, 비공개(HIDDEN)가 아닌 작품을 다시 공개하려 함 |
| `SCENE_CODE_DUPLICATE` | 409 | 관리자: 같은 회차에 이미 있는 장면 번호 |
| `GENRE_CODE_DUPLICATE` | 409 | 관리자: 이미 있는 장르 code |
| `GENRE_IN_USE` | 409 | 관리자: 작품이 쓰는 장르 삭제 |
| `ADMIN_USERNAME_DUPLICATE` | 409 | 관리자: 이미 있는 아이디 (루트 아이디 포함) |
| `ADMIN_TWO_FACTOR_ALREADY_ON` / `ADMIN_TWO_FACTOR_SETUP_REQUIRED` | 409 | 관리자 2단계 인증: 이미 켜져 있음 / 등록을 시작하지 않고 켜려고 함 |
| `CONCURRENT_EDIT` | 409 | 관리자: 같은 작품에 회차를 동시에 만들어 번호가 겹침 → 다시 시도 |
| `CONCURRENT_CHOICE` | 409 | 같은 세션에 선택이 동시에 들어옴 (낙관적 락 실패) → 프론트는 세션을 다시 조회 |
| `ADMIN_LOGIN_LOCKED` | 429 | 관리자 로그인: 같은 아이디로 5번 연속 실패 → 그 아이디만 15분 잠금 |
| `RATE_LIMITED` | 429 | 요청이 너무 많음: 같은 IP에서 API 초당 10번(순간 40번까지), 관리자 로그인 분당 5번(순간 5번까지)을 넘음. Spring이 아니라 nginx가 같은 형식으로 응답 ([security.md](security.md) 15번) |
| `INTERNAL_ERROR` | 500 | 예상하지 못한 서버 오류. 내부 내용은 응답하지 않고 서버 로그에만 남김 |

## 2. 화면별 API 한눈에 보기

| 화면 | API |
|---|---|
| 01 홈 | `GET /genres`, `GET /stories?genre=` |
| 02 작품 상세 | `GET /stories/{storyId}`, `GET /episodes/{episodeId}/sessions/current` (이어보기) |
| 03 플레이 | `POST /episodes/{episodeId}/sessions`, `GET /sessions/{sessionId}`, `POST /sessions/{sessionId}/advance` (자동 진행) |
| 03 플레이 · 조사 모드 | (03 응답의 `scene.investigation`), `POST /sessions/{sessionId}/unlock` (자물쇠) |
| 04 선택 | (03 응답에 선택지 포함) |
| 05 선택 결과 | `POST /sessions/{sessionId}/choices` |
| 06 엔딩 | (05 응답의 다음 장면이 엔딩이면 엔딩 정보 포함) |
| 07 엔딩 도감 | `GET /me/endings?storyId=` |
| 09 내 기록 지우기 | `DELETE /me` |
| 10 로그인·가입 동의·로그인 완료 | `POST /auth/login/{provider}`, `GET /auth/result`, `GET·POST /auth/signup` |
| 14 내 계정 (`/me`), 홈·엔딩 도감·보관함 아래 계정 상자 | `GET /me/account` (탈퇴는 `DELETE /me`) |
| 11 보관함 (최근 플레이 + 나중에 볼 작품) | `GET /me/plays`, `GET /me/bookmarks` |
| 02 작품 상세의 보관 버튼 | `GET·PUT·DELETE /me/bookmarks/{storyId}` |
| 08 관리자 에디터 | `/api/admin/**` (4장) |
| 공통 | `POST /visitors`, `POST /events` |

## 3. 사용자 API

### 3.1 방문자 발급 — `POST /api/visitors`
처음 접속(저장된 UUID 없음)할 때 한 번 호출합니다. 첫 유입 경로를 같이 저장합니다.

- **로봇 표시** (2026-12-25, V15): 검색·SEO 로봇도 화면을 실행하면 방문자를 만듦(운영 기록에서 Googlebot·AhrefsBot·Baiduspider 확인). 서버가 `User-Agent`를 보고 이름을 밝힌 로봇이거나 비어 있으면 `visitor.is_bot = true`. 응답·동작은 같고, 운영 지표에서만 뺌([kpi.md](../01-planning/kpi.md)). `User-Agent` 자체는 저장하지 않음

```json
// Request
{ "utmSource": "instagram", "utmMedium": "reels", "utmCampaign": "mystery01_teaser" }

// 201 Created
{ "visitorId": "8f14e45f-ceea-4f6a-9e2b-1c2d3e4f5a6b" }
```

### 3.2 방문 이벤트 — `POST /api/events`
앱을 열 때마다 호출합니다(`VISIT`). 시작·선택·엔딩 이벤트는 해당 API 안에서 서버가 기록하므로 프론트가 따로 보내지 않습니다. → 프론트가 이벤트를 빠뜨려도 지표가 틀어지지 않습니다.

```json
// Request (헤더: X-Visitor-Id)
{ "type": "VISIT", "utmSource": "instagram", "path": "/stories/2" }

// 204 No Content
```

### 3.3 장르 목록 — `GET /api/genres`
홈의 장르 칩. 작품 수를 같이 내려서 "준비 중" 장르를 구분합니다.

```json
// 200 OK
[
  { "code": "ROMANCE", "name": "로맨스", "storyCount": 1 },
  { "code": "MYSTERY", "name": "미스터리·추리", "storyCount": 1 },
  { "code": "COMEDY", "name": "코미디", "storyCount": 0 }
]
```

### 3.4 작품 목록 — `GET /api/stories?genre=ROMANCE`
`genre`를 빼면 전체. 공개(PUBLISHED)된 작품만 최신순으로 내려갑니다. 단 **관리자가 홈 대표로 지정한 작품(`featured`)은 맨 앞**(홈의 큰 카드, 4.0-2). 카드 색은 `primaryGenre`로 정합니다.

- 없는 장르 코드면 빈 목록
- `genres`는 장르 정렬 순서(`genre.sort_order`)대로
- `episodeCount`는 공개 회차 수, `choiceCount`·`endingCount`는 공개 회차의 값을 모두 더한 값
- `thumbnailUrl`은 지금은 `story.cover_key`와 같은 이미지. 썸네일을 따로 둘지는 [ ]
- `isNew`: 첫 회차를 공개하고 7일 안 (`MIN(episode.published_at)`). 비공개했다 다시 공개해도 처음 공개 시각 기준
- `hot`: 최근 7일 동안 플레이를 시작한 **사람 수**(방문자 중복 없이, 같은 사람이 여러 번 해도 1명)가 많은 공개 작품 상위 2개(한 명이라도 플레이했으면 후보. 처음엔 10명 이상이었으나 2026-12-13 사용자 요청으로 뺌). 장르 필터와 관계없이 전체 공개 작품 기준. NEW와 HOT은 둘 다 붙을 수 있음 (2026-12-13 사용자 결정)
- 쿼리 3번: 작품+장르(fetch join), 회차 집계(IN + GROUP BY), HOT(`play_session` 최근 7일, 인덱스 `started_at, episode_id`)

```json
// 200 OK
[
  {
    "id": 2,
    "title": "정전 3분",
    "logline": "불이 들어오자 회장의 노트북이 사라졌다. 용의자는 세 명.",
    "thumbnailUrl": "https://cdn.example.com/stories/2/thumb.webp",
    "primaryGenre": "MYSTERY",
    "genres": ["MYSTERY"],
    "episodeCount": 1,
    "choiceCount": 3,
    "endingCount": 4,
    "featured": false,
    "isNew": true,
    "hot": false
  }
]
```

### 3.5 작품 상세 — `GET /api/stories/{storyId}`
헤더에 방문자가 있으면 내가 발견한 엔딩 수(`myEndingCount`, 같은 엔딩을 여러 번 봐도 1개)를 같이 내립니다. 헤더가 없거나 등록되지 않은 방문자면 401이 아니라 `myEndingCount: null`로 조회합니다. 공개되지 않았거나 없는 작품은 404 `STORY_NOT_FOUND`, 회차는 공개된 것만 `episodeNo` 순서로 내립니다.

```json
// 200 OK
{
  "id": 1,
  "title": "우산 하나 거리",
  "logline": "매일 도서관 같은 자리에 앉는 그 사람. 오늘 비가 오는데, 그 사람에게 우산이 없다.",
  "coverUrl": "https://cdn.example.com/stories/1/cover.webp",
  "primaryGenre": "ROMANCE",
  "genres": ["ROMANCE", "SLICE_OF_LIFE"],
  "episodes": [
    { "id": 1, "episodeNo": 1, "title": "1화", "free": true, "pointPrice": null, "purchased": false, "choiceCount": 3, "endingCount": 4, "myEndingCount": 0 }
  ]
}
```

- `free` (F-12, 2026-12-16): 무료 회차인지. 작품마다 **1~2화 무료, 3화부터 유료** ([service-plan.md](../01-planning/service-plan.md) 8장). 서버가 회차 번호로 정함(`Episode.FREE_EPISODE_COUNT`). 화면은 회차가 둘 이상이면 회차 목록에 무료·가격·열림을 표시
- `pointPrice` (2026-12-31): 여는 데 드는 포인트, 무료면 null. 지금은 모든 유료 회차가 100P(`Episode.POINT_PRICE`). `purchased`: 내가 이미 연 유료 회차인지

### 3.6 이어보기 — `GET /api/episodes/{episodeId}/sessions/current`
엔딩에 도달하지 않은 내 최근 세션. 없으면 `204 No Content` → "이어보기" 버튼을 숨깁니다.

```json
// 200 OK
{ "sessionId": 31, "currentSceneCode": "S3", "choicesMade": 1 }
```

### 3.7 플레이 시작 — `POST /api/episodes/{episodeId}/sessions`
새 세션을 만들고 시작 장면을 바로 내려줍니다. `START` 이벤트 기록.

```json
// 201 Created
{
  "sessionId": 32,
  "episode": { "episodeId": 1, "episodeNo": 1, "storyId": 1, "storyTitle": "우산 하나 거리", "primaryGenre": "ROMANCE" },
  "scene": {
    "id": 101,
    "code": "S1",
    "summary": "비 오는 도서관 앞, 우산 없는 그 사람",
    "mediaUrl": "https://cdn.example.com/episodes/1/s1.webp",
    "mediaType": "IMAGE",
    "dialogue": [
      { "speaker": "그 사람", "text": "…우산, 안 가져왔어요?", "mediaUrl": null },
      { "speaker": null, "text": "빗소리가 점점 커진다.", "mediaUrl": "https://cdn.example.com/scenes/s1-umbrella.webp", "audioUrl": null }
    ],
    "choices": [
      { "id": 201, "key": "A", "label": "우산을 같이 쓰자고 한다" },
      { "id": 202, "key": "B", "label": "모른 척 먼저 간다" }
    ],
    "ending": null
  },
  "progress": { "choicesMade": 0, "totalChoices": 3 }
}
```

- `choices`가 비어 있고 `ending`이 null이면 **자동 진행 장면**(합류 등)입니다. 대사를 다 보면 프론트가 `POST /sessions/{id}/advance`(3.9-1)를 호출합니다. `ending`이 있으면 엔딩 장면입니다.
- 회차와 작품이 모두 공개(PUBLISHED)여야 시작할 수 있습니다. 아니면 404 `EPISODE_NOT_FOUND`.
- 유료 회차(3화부터)는 포인트로 연 회원만 시작할 수 있습니다(3.22). 아니면 403 `EPISODE_NOT_PURCHASED`, 세션을 만들지 않음 (F-12)
- **2화부터는 앞 화에서 이어집니다** (P-22, 2026-12-16): 시작 장면을 요청으로 받지 않고, 서버가 이 방문자가 **앞 화에서 가장 최근에 끝낸 세션**의 결말로 `episode_entry`를 찾아 정합니다. 새 세션의 `prev_session_id`에 그 세션을 남김. 앞 화를 끝내지 않았거나 그 결말이 이 회차로 이어지지 않으면(최종 엔딩) 409 `PREVIOUS_EPISODE_NOT_FINISHED`. 앞 화를 다시 해서 다른 결말을 보면 다음 화는 새 결말을 따름
- `dialogue`는 대사 여러 줄을 탭으로 넘기기 위해 배열로 내립니다. DB에는 JSON 문자열로 저장합니다.
- 대사 줄의 `mediaUrl`: **이 줄부터 바꿔 보여줄 그림**(이미지만). null이면 앞 줄의 그림, 앞에도 없으면 장면 `mediaUrl`. 한 장면의 대사가 길어도 그림이 멈춰 있지 않게 장면 안에서 컷을 바꿈. 프론트는 지금 장면의 줄 그림을 미리 받아 두고, 그림이 바뀌는 줄에서 앞 그림 위로 겹쳐 나타나게 함(움직임 줄이기면 바로). 다음 장면의 그림은 첫 줄 기준으로 미리 받음
- 대사 줄의 `audioUrl` (2026-12-13): **이 줄의 음성**(m4a·mp3). 없으면 null(앞 줄 것을 이어 쓰지 않음). 프론트는 사용자가 대사 카드의 "소리"를 켰을 때만 재생(기본 끔, 브라우저에 기억)하고, 소리가 켜져 있을 때만 지금 장면의 음성을 미리 받음. 자동 넘김이 켜져 있으면 음성이 끝난 뒤 0.6초 쉬고 넘김. "소리" 버튼은 음성이 있는 장면에서만 보임
- 대사 줄의 `effect` (2026-12-31): 대사 카드 대신 보여줄 **연출**. 없으면 null(보통 대사)

  | 값 | 화면 | `text` | `speaker` |
  |---|---|---|---|
  | `CUT` | 그림만 | 그림의 대체 텍스트 (화면에는 안 보임) | 안 씀 |
  | `ALERT` | 위에서 내려오는 메시지 알림 | 알림 내용 | 보낸 사람 |
  | `STAMP` | 그림 위 큰 글자 | 큰 글자 | 안 씀 |
  | `TITLE` | 제목 화면 (작품 제목 + 부제) | 부제 | 안 씀 |
  | `SEARCH` | 검색창에 한 글자씩 입력 | 검색어 | 안 씀 |

  연출 줄에도 `mediaUrl`·`audioUrl`을 붙일 수 있음. 선택 화면의 질문과 엔딩 화면 본문에는 연출 줄을 쓰지 않음
- `episode`: 새로고침·이어보기로 플레이 화면에 바로 들어와도 테마 색(대표 장르)·나가기 링크(작품)·상단 표시(제목·회차)·처음부터 다시(회차)를 알 수 있게 내립니다. 세션 조회는 세션·장면·회차·작품·장르를 한 번에 가져와 쿼리 4번 (`PlayApiTest`)
- `summary`: 장면 한 줄 요약. 장면 이미지의 대체 텍스트로 씁니다 ([compliance.md](../01-planning/compliance.md) 13)
- `investigation` ([investigation.md](investigation.md)): 조사 장면이면 단서·자물쇠, 아니면 null. **정답은 내리지 않음**
  ```json
  "investigation": {
    "hotspots": [ { "no": 1, "label": "사진 액자", "x": 62.5, "y": 30.0, "width": 14.0, "height": 10.0,
                    "mediaUrl": null, "text": "뒷면: 생일 케이크 모음 — 도윤 3월 2일 · 민서 11월 27일" } ],
    "lock": { "prompt": "금고 비밀번호 4자리", "answerType": "DIGITS", "answerLength": 4,
              "x": 40.0, "y": 20.0, "width": 18.0, "height": 12.0, "hints": ["…", "…", "…"] }
  }
  ```

### 3.8 세션 조회 — `GET /api/sessions/{sessionId}`
이어보기·새로고침할 때 현재 장면을 다시 받습니다. 응답은 3.7과 같습니다. 다른 방문자의 세션이면 403 `SESSION_NOT_OWNED`, 없으면 404 `SESSION_NOT_FOUND`.

### 3.9 선택하기 — `POST /api/sessions/{sessionId}/choices`
선택을 기록하고 **선택 비율 + 내 경로 + 다음 장면**을 한 번에 돌려줍니다. 화면 04 → 05 → 03(또는 06)이 이 한 번의 호출로 이어집니다.

```json
// Request
{ "choiceId": 201 }

// 200 OK
{
  "result": {
    "totalPicks": 2041,
    "options": [
      { "choiceId": 201, "label": "우산을 같이 쓰자고 한다", "percent": 63, "mine": true },
      { "choiceId": 202, "label": "모른 척 먼저 간다", "percent": 37, "mine": false }
    ]
  },
  "path": ["S1", "S2-A"],
  "nextScene": { "id": 103, "code": "S2-A", "...": "3.7의 scene과 같은 구조" },
  "progress": { "choicesMade": 1, "totalChoices": 3 }
}
```

서버에서 하는 일 (한 트랜잭션):
1. 세션이 내 것인지(403), 끝나지 않았는지(409 `SESSION_FINISHED`), `choiceId`가 **현재 장면의 선택지**인지(400) 확인
2. 세션의 `current_scene_id`를 다음 장면으로 변경하고 **이 UPDATE를 먼저 DB에 보냄**(버전 확인). 같은 세션에 동시에 두 번 오면 두 번째는 409 `CONCURRENT_CHOICE`
3. `choice_log` 추가, `CHOICE` 이벤트 기록
4. 다음 장면이 엔딩이면 `finished_at`, `ending_scene_id` 기록 + `ENDING` 이벤트
5. 비율은 `choice_stat`(1분마다 스케줄러 집계)에서 읽음 → **최대 1분 늦게 반영될 수 있음**. 매 요청마다 `choice_log`를 `COUNT` 하지 않으려는 선택 (T-05)
   - 방금 고른 선택은 아직 집계 전이라 **내 선택 1표를 더해서** 계산. 첫 플레이어도 0%가 아니라 100%를 봄
   - %는 합이 100이 되게 최대 나머지 방식으로 나눔 (그냥 반올림하면 51+50=101이 될 수 있음)

`path`는 지나온 장면 코드입니다. 시작 장면 → 고른 선택지의 앞뒤 장면(자동 진행 장면 포함) → 현재 장면 순서입니다. 예: `["S1", "S2-B", "S3", "E1"]`

엔딩일 때 `nextScene.ending`:

```json
{
  "code": "E2",
  "endingNo": 2,
  "totalEndings": 4,
  "title": "억울한 누명",
  "result": "WRONG",
  "isNew": true,
  "reachedPercent": 27,
  "episodeEnd": false,
  "nextEpisode": null
}
```

`result`는 추리물의 판정(`CORRECT`, `PARTIAL`, `WRONG`)이고, 로맨스처럼 정답이 없는 장르는 `null`입니다.

- `endingNo` / `totalEndings`: 회차의 엔딩 중 몇 번째인지 / 회차의 엔딩 수. 순서는 장면 코드 순으로 엔딩 도감(3.10)과 같음 (`E10`처럼 두 자리가 되면 문자열 순서라 `E2`보다 앞에 옴 → 엔딩은 9개까지로 운영)
- `isNew`: 이 세션보다 먼저 같은 엔딩을 본 적이 없으면 true
- `reachedPercent`: 이 회차를 끝까지 플레이한 세션 중 이 엔딩에 도달한 비율. 1분마다 다시 세는 `ending_stat`에서 읽음(**최대 1분 늦게 반영**). 방금 끝난 내 세션은 아직 집계 전이라 1건 더해서 계산 → 첫 플레이어도 100% (ERD, V6)
- `episodeEnd` (P-22, 2026-12-16): 회차 결말(다음 화에 계속)이면 true, 최종 엔딩이면 false. 화면은 회차 결말이면 THE END 대신 TO BE CONTINUED, 엔딩 도감 대신 다음 화로
- `nextEpisode`: 회차 결말이고 다음 화가 공개돼 있으면 `{ "id": 12, "episodeNo": 2, "free": true, "pointPrice": null, "purchased": false }`, 아니면 null("다음 화는 준비 중"). 유료이고 아직 열지 않았으면 버튼이 "N화 열기 · 100P" (3.22). 회차 결말일 때만 회차를 한 번 더 조회

### 3.9-1 자동 진행 — `POST /api/sessions/{sessionId}/advance`
선택지 없이 다음 장면으로 넘어가는 장면(예: S2-A·S2-B → 합류 S3)에서 호출합니다. 장면의 `next_scene_id`로 이동하고 응답은 3.7과 같습니다.

- 선택이 아니라서 `choice_log`·선택 비율·`choicesMade`에 들어가지 않습니다.
- 선택지가 있는 장면이면 400 `SCENE_NOT_AUTO_ADVANCE`. 소유자·종료·동시 요청 규칙은 3.9와 같습니다.
- 처음 명세에는 "자동 진행"만 있고 다음 장면을 저장할 곳과 이동 방법이 없어서 추가했습니다 (ERD `scene.next_scene_id`, V4).

### 3.9-2 자물쇠 풀기 — `POST /api/sessions/{sessionId}/unlock`
조사 장면의 자물쇠 정답을 확인합니다. 규칙 전체는 [investigation.md](investigation.md) 6장.

```json
// Request
{ "answer": "7211" }

// 200 OK, 정답: 자동 진행(3.9-1)과 같이 next_scene_id로 이동
{ "correct": true, "sessionId": 32, "episode": { "...": "3.7과 같음" }, "scene": { "...": "다음 장면" }, "progress": { "...": "" } }

// 200 OK, 오답: 세션은 그대로
{ "correct": false }
```
- 비교 전 정규화: 공백 제거, NFC, 영문 소문자. 숫자형에 숫자 외 글자가 있으면 오답
- 오답은 게임 결과라 4xx가 아니라 200. 시도 횟수 제한 없음 (계정·다른 사람 데이터와 무관)
- 시도마다 `UNLOCK` 이벤트(`sessionId`, `sceneId`, `correct`). 입력한 답은 남기지 않음
- `answer`는 100자까지, 없으면 400 `INVALID_REQUEST`
- 자물쇠 없는 장면이면 400 `SCENE_NOT_LOCKED`. 소유자·종료·동시 요청 규칙은 3.9와 같음

### 3.10 엔딩 도감 — `GET /api/me/endings?storyId=2`
본 엔딩은 내용을, 못 본 엔딩은 힌트만 내립니다. 분포(`reachedPercent`)는 모두 공개합니다.

- 못 본 엔딩의 제목·썸네일·판정은 **응답에 아예 넣지 않습니다**(스포일러 방지, 프론트에서 숨기는 것이 아님). 값이 없는 필드는 JSON에서 생략
- `episodeNo`: 작품에 회차가 여러 개면 엔딩 코드(E1…)가 회차마다 겹치므로 같이 내림
- **최종 엔딩만** 내림 (P-22). 회차 결말(다음 화에 계속)은 도감에 넣지 않음. "N화 결말"을 따로 보여 줄지는 [ ]
- `hidden`은 본 엔딩·못 본 엔딩 모두에 내림
- `reachedPercent`: 회차를 끝까지 플레이한 세션 중 비율. 회차 안에서 합이 100. `totalPlays`는 엔딩에 도달한 세션 수. 둘 다 `ending_stat`(1분마다 다시 셈)에서 읽음
- 방문자 헤더 필수(없으면 401), 공개되지 않은 작품은 404 `STORY_NOT_FOUND`
- 쿼리 6번 (방문자 확인, 작품, 회차, 엔딩 장면, 내가 본 엔딩, 분포). 분포는 집계 테이블 `ending_stat`의 엔딩 수만큼만 읽음

```json
// 200 OK
{
  "storyId": 2,
  "found": 2,
  "total": 4,
  "totalPlays": 1312,
  "endings": [
    { "code": "E1", "found": true,  "title": "진상 해결",   "thumbnailUrl": "https://cdn.example.com/episodes/2/e1.webp", "result": "CORRECT", "reachedPercent": 41 },
    { "code": "E2", "found": true,  "title": "억울한 누명", "thumbnailUrl": "https://cdn.example.com/episodes/2/e2.webp", "result": "WRONG",   "reachedPercent": 27 },
    { "code": "E3", "found": false, "hint": "막내를 더 캐물어 본다면?",  "reachedPercent": 24 },
    { "code": "E4", "found": false, "hint": "노트북은 처음부터…?", "hidden": true, "reachedPercent": 8 }
  ]
}
```

### 3.11 내 기록 지우기 — `DELETE /api/me`
이 방문자의 기록을 모두 지웁니다 ([compliance.md](../01-planning/compliance.md) 20번, 화면 09).

- 지우는 것: 플레이 세션, 선택 기록(`choice_log`), 이벤트(`event_log`), 보관함(`story_bookmark`), 방문자(`visitor`, 첫 유입 경로 포함). 회원의 대표 방문자면 회원(`member`)도 지움 = 탈퇴
- 탈퇴(카카오 회원): 지우기 전에 카카오 "연결 끊기" API를 부름 (카카오 가이드: 탈퇴 과정에 연결 해제 요청을 반드시 포함). 액세스 토큰을 저장하지 않아 앱 어드민 키(`KAKAO_ADMIN_KEY`) + 회원번호로 호출
  - 끊기에 실패하면 503 `SOCIAL_UNLINK_FAILED`, 아무것도 지우지 않음. 이미 끊긴 사용자(카카오 `-101`)는 성공으로 봄
  - 외부 호출은 기록을 지우는 DB 트랜잭션 밖에서 먼저 함 (기다리는 동안 행을 잠가 두지 않게)
  - Google 회원은 서버가 끊지 않음: 토큰을 저장하지 않고 Google 가이드에 요구가 없음. 사용자가 Google 계정 설정에서 직접 끊을 수 있다고 탈퇴 화면·처리방침에 안내
  - 1년 쓰지 않아 지울 때(InactiveVisitorCleaner)도 같은 규칙: 끊지 못한 회원은 그날 지우지 않고 다음 날 다시 시도
- 남는 것: 이미 집계된 선택 비율(`choice_stat`). 누가 골랐는지 알 수 없는 합계
- 방문자 헤더 필수. 이미 지운 ID면 401 `VISITOR_NOT_FOUND` → 프론트는 지울 게 없다는 뜻이라 성공으로 봄
- 화면: 비회원은 "내 기록 지우기", 로그인한 기기는 같은 시트가 "탈퇴하기"로 보임. 탈퇴는 내 계정 화면(`/me` → `/me/erase`, 시트를 내 계정 위에 띄움)에서 들어감. 푸터의 "내 기록 지우기"(`/me/records`)도 같은 시트
- 프론트는 성공하면 `localStorage`의 방문자 ID를 지우고 홈을 새로 엶. 다음 요청 때 새 방문자를 발급받음 (지운 기록과 이어지지 않음)
- 지우는 순간 같은 방문자의 플레이 요청이 동시에 오면: 지우기보다 먼저 끝난 요청은 같이 지워지고, 늦은 요청은 401 `VISITOR_NOT_FOUND` 또는 409 `CONCURRENT_CHOICE` ([choice-concurrency.md](../03-implementation/choice-concurrency.md) "내 기록 지우기와 겹칠 때")

```
// 204 No Content
```

### 3.12 회원 로그인 시작 — `POST /api/auth/login/{provider}`
`provider`: `kakao`, `google` (service-plan.md 8장 F-11). 로그인하지 않아도 플레이할 수 있고, 로그인하면 기록이 계정에 저장돼 다른 기기에서도 이어 봄.

**구조: 회원 1명 = 대표 방문자 1개.** 플레이 기록·엔딩 도감은 지금처럼 방문자에 묶여 있고, 회원은 대표 방문자를 가리킴.
다른 기기에서 로그인하면 그 기기의 익명 기록을 대표 방문자로 옮기고(합치기), 그 기기도 대표 방문자 UUID를 씀. 그래서 플레이·도감 API는 바뀌지 않음.

1. 프론트: 방문자 헤더를 붙여 이 API 호출 → 서버는 이 기기 방문자를 세션에 적어 둠
2. 응답 주소(`/api/auth/oauth2/authorization/kakao`)로 이동 → Spring Security가 카카오·구글 로그인 화면으로 보냄
3. 카카오·구글이 `/api/auth/oauth2/callback/{provider}`로 돌려보냄 → 로그인 식별자(카카오 회원번호, 구글 `sub`)만 읽음
   - 가입한 회원: 이 기기 기록을 대표 방문자로 합치고 → `/login/complete` (3.13)
   - 처음: 회원을 만들지 않고 → `/signup` (3.14, 동의를 받은 뒤 만듦)
   - 취소·실패 → `/login/complete?error`

- 방문자 헤더 필수 (없으면 401): 다른 사이트는 이 헤더를 붙일 수 없어 몰래 로그인을 시작시킬 수 없음. 돌아오는 요청은 OAuth2 `state`로 위조를 막음 (security.md 8번)
- 합치기: 플레이 세션·이벤트를 대표 방문자로 옮기고(선택 기록은 세션을 따라감) 빈 방문자는 지움. 이 기기가 이미 다른 회원의 대표 방문자면 옮기지 않음
  - 두 기기에 같은 회차를 하던 세션이 있으면 나중에 시작한 쪽이 이어보기(3.6)가 됨. 엔딩 도감은 합쳐짐
- 로그아웃: 서버 요청 없음. 프론트가 이 기기에서 대표 UUID를 지우고 새 익명 방문자를 받음 (서버 기록은 그대로, 다시 로그인하면 돌아옴)

```json
// 200
{ "authorizationUrl": "/api/auth/oauth2/authorization/kakao" }
```

### 3.13 로그인 결과 — `GET /api/auth/result`
가입한 회원이 돌아왔을 때 `/login/complete` 화면이 **한 번** 읽음. 프론트는 `visitorId`를 `localStorage`에 저장하고 이후 `X-Visitor-Id`로 보냄.

- 방문자 헤더 없이 보냄: 이 기기 방문자는 합쳐져 지워졌을 수 있음. 세션 쿠키로만 찾고, 다른 사이트는 응답을 읽을 수 없음(CORS 없음)
- 한 번 읽으면 지움. 없으면 409 `LOGIN_NOT_PENDING`
- 로그인 완료 화면은 방문 이벤트(3.2)를 보내지 않음: 지워진 이 기기 방문자로 보내면 401 → 새 익명 방문자를 발급받아 로그인 결과를 덮어쓸 수 있음. "계속하기"가 앱을 새로 열 때 대표 방문자로 보냄

```json
// 200
{ "visitorId": "550e8400-e29b-41d4-a716-446655440000", "newMember": false, "mergedSessions": 1 }
```

### 3.14 가입 — `GET /api/auth/signup`, `POST /api/auth/signup`
처음 로그인한 사람만. 필수 동의 3개를 받은 뒤에만 회원을 만듦 (compliance.md 6번·만 14세 미만). 미리 체크해 두지 않음.

- `GET`: 가입 동의 화면에 보여 줄 로그인 수단 `{ "provider": "KAKAO" }`. 대기 정보가 없으면 409 `LOGIN_NOT_PENDING`
- `POST`: 방문자 헤더 필수. 이 기기 방문자를 그대로 대표 방문자로 씀 → 지금까지의 기록이 그대로 이어짐 (이 기기가 다른 회원의 대표 방문자면 새 방문자를 만듦)
- 저장하는 것: 로그인 식별자, 동의 시각 3개(이용약관·개인정보 수집·이용·만 14세 이상), 가입·마지막 로그인 시각. 닉네임·이메일은 받지 않음
- 두 번 눌러 이미 가입됐으면 로그인으로 처리

```json
// Request
{ "agreeTerms": true, "agreePrivacy": true, "over14": true }

// 201 (하나라도 false면 400 INVALID_REQUEST)
{ "visitorId": "550e8400-e29b-41d4-a716-446655440000", "newMember": true, "mergedSessions": 0 }
```

### 3.15 내 계정 — `GET /api/me/account`
이 기기가 회원으로 로그인돼 있는지(= 지금 방문자가 회원의 대표 방문자인지)와, 회원이면 내 계정 화면(14)에 보여 줄 값. 계정 상자(홈·엔딩 도감·보관함 아래)와 내 계정 화면이 씀.

```json
// 200 회원
{ "linked": true, "memberId": 12, "provider": "KAKAO",
  "joinedAt": "2026-12-09T22:40:17", "lastLoginAt": "2026-12-09T22:40:17",
  "agreements": { "terms": "2026-12-09T22:40:17", "privacy": "2026-12-09T22:40:17", "age": "2026-12-09T22:40:17" } }
// 익명 방문자
{ "linked": false, "memberId": null, "provider": null, "joinedAt": null, "lastLoginAt": null, "agreements": null }
```

- 서버가 가진 회원 정보를 그대로 보여 줌(처리방침에 적은 항목을 사용자가 직접 확인). 새로 받는 정보는 없음
- 로그인 식별자 원문(카카오 회원번호·구글 sub)과 대표 방문자 UUID는 내보내지 않음: 화면에 쓸 일이 없음
- `memberId`: 문의할 때 알려 주는 **회원번호**(2026-12-24 추가). 이름·이메일을 받지 않아 관리자가 회원을 찾을 값이 이것뿐 (4.0-5). 사용자 API는 회원번호를 받지 않으므로(모두 `X-Visitor-Id` 기준) 번호를 알아도 남의 기록에 접근할 수 없음
- `agreements`: 가입 때 받은 필수 동의 3개(이용약관, 개인정보 수집·이용, 만 14세 이상)의 시각. 지금은 가입 때 한 번에 받아 셋 다 같음

### 3.16 나중에 볼 작품 — `/api/me/bookmarks`
작품을 보관함에 담아 두기. 엔딩 도감처럼 **방문자에 묶음**: 로그인하지 않아도 쓰고, 로그인하면 대표 방문자로 합쳐짐(3.12, 같은 작품은 하나만 남기고 먼저 담은 시각 유지). 내 기록 지우기·탈퇴·1년 삭제(3.11) 때 같이 지움.

| Method | Path | 응답 |
|---|---|---|
| GET | `/me/bookmarks` | 최근에 담은 순, 공개 작품만, 최대 100개 |
| GET | `/me/bookmarks/{storyId}` | `{ "bookmarked": true }` (작품 상세 버튼 상태) |
| PUT | `/me/bookmarks/{storyId}` | 204. 이미 있으면 그대로(처음 담은 시각 유지). 없거나 공개 전 작품이면 404 `STORY_NOT_FOUND` |
| DELETE | `/me/bookmarks/{storyId}` | 204. 없어도 204 |

- 담기·빼기가 `PUT`·`DELETE`인 이유: 같은 요청을 여러 번 보내도 결과가 같음 → 버튼을 빠르게 두 번 눌러도, 네트워크가 재시도해도 상태가 꼬이지 않음
- 담아 둔 작품이 나중에 비공개가 되면 목록에서만 빠짐(기록은 남아 다시 공개되면 보임)
- 방문자 헤더 필수 (없으면 401)

```json
// GET /me/bookmarks → 200
[{ "storyId": 1, "title": "우산 하나 거리", "logline": "…", "thumbnailUrl": "https://…", "primaryGenre": "ROMANCE",
   "bookmarkedAt": "2026-12-07T21:30:00" }]
```

### 3.17 내 플레이 목록 — `GET /api/me/plays`
회차마다 **가장 최근 플레이 한 줄**, 최근에 플레이한 순(시작·엔딩 시각 중 늦은 것), 최대 100개. 공개 회차만.

- 진행 중(`finished: false`)이면 `sessionId`로 플레이 화면에 바로 들어감 (= 그 회차의 이어보기)
- 끝났으면 `endingTitle`에 본 엔딩. `foundEndings`는 그 회차에서 지금까지 본 서로 다른 엔딩 수 (엔딩 도감과 같은 기준)
- 정렬 기준에 선택 시각은 넣지 않음: 선택 기록까지 읽어야 해서. 화면 순서에는 시작·엔딩 시각으로 충분하다고 봄
- 방문자 헤더 필수 (없으면 401)

```json
// 200
[{ "sessionId": 42, "storyId": 1, "storyTitle": "우산 하나 거리", "thumbnailUrl": "https://…", "primaryGenre": "ROMANCE",
   "episodeId": 1, "episodeNo": 1, "episodeTitle": "1화", "finished": false, "endingTitle": null,
   "foundEndings": 1, "endingCount": 4, "lastPlayedAt": "2026-12-07T21:30:00" }]
```

### 3.19 내 포인트 — `GET /api/me/points` (F-13, 2026-12-16)
잔액·소멸 예정·최근 내역 50줄. **회원만**: 지금 방문자가 회원의 대표 방문자가 아니면 401 `MEMBER_LOGIN_REQUIRED` (3.15와 같은 기준). 화면은 내 계정 요약의 잔액과 "포인트 내역"(`/me/points`)

```json
// 200
{ "balance": 40,
  "expiring": [ { "expiresAt": "2027-01-15T00:00:00", "amount": 30 } ],
  "history": [ { "id": 2, "reason": "COUPON",     "amount": 30, "balanceAfter": 40, "expiresAt": "2027-01-15T00:00:00", "createdAt": "2026-12-16T12:00:00" },
               { "id": 1, "reason": "ATTENDANCE", "amount": 10, "balanceAfter": 10, "expiresAt": null, "createdAt": "2026-12-15T12:00:00" } ] }
```
- `reason`: 적립 `ATTENDANCE`(출석, F-17)·`COUPON`(쿠폰, F-18)·`CHARGE_BONUS`(충전 보너스, F-14), 사용 `EPISODE_PURCHASE`(회차 구매, F-16), 소멸 `EXPIRED`. `amount`는 적립 +, 사용·소멸 -
- `expiring`: 아직 남은 적립을 소멸 시각별로 (가까운 순, compliance.md "포인트 유효기간·소멸 예정은 잔액 화면에 표시"). 소멸 없는 적립은 들어가지 않음
- `balance`: 매일 0시 10분 소멸 배치 전이라도 소멸 시각이 지난 적립은 빼고 보여 줌
- 적립·사용 전용 API는 없음: 적립은 출석(3.20)·쿠폰(F-18, 아직), 사용은 회차 열기(3.22)가 서버 안에서 원장(`PointLedger`)을 부름. 금액은 요청으로 받지 않고 서버가 정함 (security.md 4·5번)
- 알아 둘 것: 조회는 대표 방문자 UUID로 회원을 찾음(3.15와 같음). 포인트를 쓰는 요청(3.22)은 로그인 세션도 확인 (security.md 8번)

### 3.20 출석 체크 — `GET·POST /api/me/attendance` (F-17, 2026-12-16)
회원만 (아니면 401 `MEMBER_LOGIN_REQUIRED`). `GET`은 상태, `POST`는 오늘 출석하고 같은 모양으로 상태를 돌려줌. 요청 본문 없음: 날짜·연속 일수·보상은 서버가 정함

- **규칙** (2026-12-16 결정): 연속 7·14·21·28일째에 100·120·140·160P. 28일을 채우면 다음 날이 새 주기 1일째(다음 보상 다시 100P). **하루라도 빠지면 연속 1일부터**. 날짜 경계는 한국 시간 0시
- 하루 한 번: 두 번째는 409 `ALREADY_ATTENDED`
- 보상은 출석과 같은 트랜잭션에서 포인트 원장에 적립(`ATTENDANCE`, 3.19). 유효기간은 [ ]라 지금은 소멸 없음

```json
// POST → 200 (7일째)
{ "attendedToday": true, "streak": 7, "cycleDay": 7, "rewardToday": 100, "daysToNextReward": 7, "nextReward": 120 }
```
- `streak`: 이어지는 연속 일수. 오늘 아직이면 어제까지, 어제도 안 왔으면 0
- `cycleDay`: 28일 주기에서 며칠째(0~28). 화면은 이걸로 이번 주 7칸을 채움
- `rewardToday`: 오늘 받은 포인트(보상 날이 아니면 0)
- `daysToNextReward`·`nextReward`: 다음 보상까지 더 출석해야 하는 날 수(1~7)와 그 양

### 3.21 알림 구독 — `/api/push/public-key`, `/api/me/push-subscription` (2026-12-24, [web-push.md](web-push.md))
로그인하지 않은 방문자도 받음 (`X-Visitor-Id`). 브라우저 하나 = 구독 하나

```
GET /api/push/public-key → 200 {"publicKey": "BPAr..."}    // VAPID 공개 키. 키 없는 서버는 404 PUSH_NOT_CONFIGURED

PUT /api/me/push-subscription
{"endpoint": "https://fcm.googleapis.com/fcm/send/...", "p256dh": "BC3x...", "auth": "aK9...",
 "notice": true, "newStory": true, "attendance": false, "agreeMarketing": true}
→ 204

POST /api/me/push-subscription/lookup  {"endpoint": "https://fcm.googleapis.com/fcm/send/..."}
→ 200 {"notice": true, "newStory": true, "attendance": false, "marketingAgreedAt": "2026-12-24T22:51:02"}
```
- `endpoint`·`p256dh`·`auth`는 브라우저(`pushManager.subscribe`)가 준 값. `endpoint`는 https이고 알려진 푸시 서비스(`fcm.googleapis.com`, `*.push.apple.com`, `updates.push.services.mozilla.com`, `*.notify.windows.com`)만, 아니면 400 `PUSH_ENDPOINT_INVALID`
- 광고성(`newStory`·`attendance`)을 하나라도 켜면 `agreeMarketing: true` 필요 (400 `PUSH_MARKETING_CONSENT_REQUIRED`). 동의 시각은 서버가 정하고, 같은 방문자가 다시 저장하면 처음 동의 시각을 유지. 광고성을 모두 끄면 동의 시각을 지움
- **셋 다 false면 이 방문자의 그 구독을 지움** (알림 끄기)
- 같은 `endpoint`가 다른 방문자로 오면(로그아웃 뒤 같은 브라우저) 그 방문자로 옮기고 동의 시각을 새로 정함
- 조회는 `endpoint`를 본문으로 받음(주소가 길고 로그에 남기지 않으려고 POST). 이 방문자의 구독이 아니면 404 `PUSH_SUBSCRIPTION_NOT_FOUND`
- `attendance`는 방문자도 켤 수 있지만 출석 리마인더는 회원(대표 방문자)에게만 감
- 로그인으로 기록을 합치면 구독도 대표 방문자로 옮기고, 내 기록 지우기·탈퇴·1년 미사용 삭제 때 같이 지움

### 3.22 포인트로 회차 열기 — `POST /api/episodes/{episodeId}/purchase` (F-16의 포인트 부분, 2026-12-31)
유료 회차(3화부터) 하나를 100P로 엶. **회원만**, 본문 없음: 가격은 서버가 정함

```json
// 201
{ "episodeId": 13, "price": 100, "balance": 20 }
```
확인 순서와 에러:
1. 회원이 아니면 401 `MEMBER_LOGIN_REQUIRED`, 이 브라우저의 로그인 세션이 그 회원이 아니거나 끝났으면 401 `MEMBER_REAUTH_REQUIRED` (security.md 8번)
2. 공개되지 않은 회차 404 `EPISODE_NOT_FOUND`, 무료 회차 400 `INVALID_REQUEST`
3. 앞 화를 끝내지 않았으면 409 `PREVIOUS_EPISODE_NOT_FINISHED`: 열어도 볼 수 없는 회차에 포인트를 쓰지 않게
4. 이미 열었으면 409 `EPISODE_ALREADY_PURCHASED`, 모자라면 400 `POINT_INSUFFICIENT`

- 구매 기록(`episode_purchase`)과 포인트 사용(원장 `EPISODE:{회차 id}`)은 한 트랜잭션
- 화면: 작품 상세 회차 목록과 회차 결말 화면의 "열기" → 확인 창에 지금·쓰는·남는 포인트를 보여 준 뒤 열고 바로 시작. 모자라면 "출석하러 가기"

### 3.18 카카오 연결 해제 웹훅 — `GET·POST /api/auth/kakao/unlink`
사용자가 **카카오 쪽에서** 이 서비스와의 연결을 끊으면(카카오계정 "연결된 서비스 관리"에서 끊기, 카카오계정 탈퇴, 카카오 고객센터 처리 등) 카카오가 부르는 주소. 우리 사이트 탈퇴(3.11)와 똑같이 그 회원과 대표 방문자의 기록을 지움. 화면에서 부르지 않음.

- 카카오 콘솔: [앱] > [웹훅] > [연결 해제 웹훅]에 `https://yournextcut.com/api/auth/kakao/unlink` 등록 (배포 후, [deploy.md](../03-implementation/deploy.md) 처음 한 번 3-1). 카카오는 HTTPS 주소에만 보냄
- 요청(카카오 문서): `Authorization: KakaoAK {대표 어드민 키}`, 파라미터 `app_id`, `user_id`(카카오 회원번호), `referrer_type`(`UNLINK_FROM_APPS`, `ACCOUNT_DELETE`, `FORCED_ACCOUNT_DELETE`, `UNLINK_FROM_ADMIN`, `INCOMPLETE_SIGN_UP`). GET(쿼리)·POST(폼) 둘 다 받음
- 진짜 카카오 요청인지: `Authorization`이 우리 `KAKAO_ADMIN_KEY`와 정확히 같을 때만 처리. 틀리거나 없으면 **401**, 아무것도 지우지 않음. 어드민 키는 카카오와 우리 서버만 앎 → `KAKAO_ADMIN_KEY`는 반드시 **대표 어드민 키**
- 응답: 카카오 요구대로 3초 안에 **200**(본문 없음). 회원이 없거나(이미 탈퇴) 지우다 실패해도 200. 카카오는 이 웹훅을 다시 보내 주지 않아서, 실패는 로그(`referrer_type`만, 회원번호 없음)로 남기고 남은 회원은 1년 미사용 삭제가 지움
- 카카오에 연결 끊기(3.11)를 다시 부르지 않음: 이미 끊긴 상태. 우리 서버가 연결 끊기를 부른 경우에는 카카오가 이 웹훅을 보내지 않음
- 이 기기의 화면: 지운 뒤 기기에 남은 방문자 ID로 요청하면 401 → 프론트가 새 익명 방문자를 받음 (지운 기록과 이어지지 않음)

## 4. 관리자 API (`/api/admin`)

| Method | Path | 설명 |
|---|---|---|
| GET | `/csrf` | CSRF 토큰 받기 (4.0) |
| POST | `/login`, `/logout` | 세션 로그인·로그아웃, 성공 시 204 (4.0) |
| GET | `/me` | 로그인한 관리자와 권한 (4.0-3) |
| PUT | `/me/password` | 내 비밀번호 바꾸기 (루트 제외) |
| GET / POST | `/accounts` | 관리자 계정 목록·만들기 **(루트 전용)** (4.0-3) |
| PATCH | `/accounts/{id}` | 활성·비활성 **(루트 전용)** |
| PUT | `/accounts/{id}/permissions` | 권한 통째로 바꾸기 **(루트 전용)** |
| POST | `/accounts/{id}/password-reset` | 임시 비밀번호 다시 발급 **(루트 전용)** |
| GET | `/audit-logs` | 수정 이력 **(루트 전용)** (4.0-4) |
| GET | `/members/{id}` | 회원 조회: 가입·동의·포인트·출석 **(`MEMBER_VIEW`, 조회도 이력에 남음)** (4.0-5) |
| GET / POST | `/genres` | 장르 목록·추가 |
| PATCH / DELETE | `/genres/{id}` | 이름·순서 수정, 삭제 (작품이 있으면 409) (4.0-1) |
| GET / POST | `/stories` | 작품 목록(DRAFT 포함)·생성 |
| GET / PATCH | `/stories/{id}` | 작품 조회·수정 (장르 태그, 대표 장르 포함) (4.0-2) |
| POST | `/stories/{id}/hide`, `/stories/{id}/show` | 작품 비공개·다시 공개 (4.0-2) |
| POST | `/stories/{id}/feature`, `/stories/{id}/unfeature` | 홈 대표(맨 위 큰 카드) 지정·풀기 (4.0-2) |
| POST | `/stories/{id}/episodes` | 회차 생성 (4.0-2) |
| PATCH | `/episodes/{id}` | 회차 제목 수정 (공개 뒤에도 가능) |
| GET | `/episodes/{id}/graph` | 에디터 화면 전체: 장면(노드) + 선택지(간선) |
| PUT | `/episodes/{id}/start-scene` | 시작 장면 지정 (`sceneId`) |
| GET·PUT | `/episodes/{id}/entries` | 다음 화 시작 장면 연결 (2화부터, 4.1-2) |
| POST | `/episodes/{id}/scenes` | 장면 추가 |
| PATCH / DELETE | `/scenes/{id}` | 장면 수정(대사·자동 진행·엔딩 정보)·삭제 |
| POST | `/scenes/{id}/choices` | 선택지 추가 (`label`, `toSceneId`) |
| PUT | `/scenes/{id}/choice-order` | 선택지 순서 변경 (`choiceIds`) |
| PATCH / DELETE | `/choices/{id}` | 선택지 수정(`label`, `toSceneId`)·삭제 |
| POST | `/media/presigned-url` | S3 업로드용 Presigned URL 발급 |
| GET | `/episodes/{id}/validation` | 그래프 검증 결과 |
| POST | `/episodes/{id}/publish` | 검증 통과 시 공개, 실패 시 409 `GRAPH_INVALID` |
| GET | `/metrics?storyId=&from=&to=` | KPI 지표 ([kpi.md](../01-planning/kpi.md)) |

### 4.0 관리자 로그인
```
GET  /api/admin/csrf   → {"headerName": "X-CSRF-TOKEN", "token": "..."}
POST /api/admin/login  (헤더 X-CSRF-TOKEN) {"username": "...", "password": "..."} → 204 + 세션 쿠키 (2단계 인증을 켠 계정은 200 {"twoFactorRequired": true} → 4.0-7)
GET  /api/admin/csrf   → 로그인하면 토큰이 바뀌므로 다시 받음
POST·PATCH·DELETE /api/admin/** 마다 X-CSRF-TOKEN 헤더
```
- 아이디는 루트(환경 변수) 먼저, 아니면 관리자 계정(DB)에서 찾음 (4.0-3). 비활성 계정은 비밀번호가 맞아도 401 `ADMIN_LOGIN_FAILED` (계정 상태를 알려주지 않음)
- `/api/admin/csrf`, `/api/admin/login`, `/api/admin/login/2fa` 말고는 로그인하지 않으면 모두 401 (없는 주소도 404가 아니라 401: 관리자 API 주소 목록을 알려주지 않음)
- 세션 쿠키 `HttpOnly; Secure; SameSite=Lax`(처음엔 Strict, 카카오·구글 로그인에서 돌아올 때 쿠키가 붙어야 해서 바꿈, Notion T-16), 30분 동안 요청이 없으면 만료
- 로그인하면 세션 id와 CSRF 토큰을 새로 만듦 (세션 고정 공격 방지)
- CSRF 토큰을 쿠키가 아니라 응답 본문으로 줌: 토큰은 서버 세션에만 두고 쿠키를 하나 더 만들지 않음. 배포 구조가 바뀌어도(도메인이 나뉘어도) 그대로 동작
- 사용자 API는 세션 쿠키를 쓰지 않아 CSRF 확인을 하지 않음
- 세션 쿠키는 `SameSite=Lax`라 다른 사이트에서 보낸 POST 등에는 붙지 않음. 관리자 화면과 API가 같은 사이트여야 바꾸는 요청에 쿠키가 전송됨 → `/api/*`를 같은 도메인으로 받아 **도메인 하나로 배포** (1단계 nginx, 2단계 CloudFront, [architecture.md](architecture.md), T-13). 로컬은 Vite 프록시

### 4.0-3 관리자 계정·권한 (Notion T-14)
- **루트**: 환경 변수 계정(`ADMIN_USERNAME`, `ADMIN_PASSWORD_HASH`). 모든 권한 + 계정 관리. DB에 없음
- **관리자**: `admin_account` 테이블. 루트가 만들고 권한을 주고 회수함. 지우지 않고 비활성화만 (이력의 "누가"가 남도록)
- 권한 확인은 서버가 **요청마다 DB에서 다시 읽어서** 함. 회수·비활성화·비밀번호 초기화는 다음 요청부터 적용 (비활성화·초기화는 그 관리자의 세션을 끊음 → 401)

| 권한 | 바꾸는 요청(POST·PUT·PATCH·DELETE)에 필요 |
|---|---|
| `STORY_EDIT` 작품 편집 | `/stories/**`, `/episodes/**`(공개 제외), `/scenes/**`, `/choices/**`, `/media/**` |
| `EPISODE_PUBLISH` 회차 공개 | `POST /episodes/{id}/publish`, `POST /stories/{id}/hide`, `POST /stories/{id}/show`, `POST /stories/{id}/feature`, `POST /stories/{id}/unfeature` (공개 여부·홈 노출을 정하는 요청) |
| `GENRE_MANAGE` 장르 관리 | `/genres/**` |
| `METRICS_VIEW` 운영 지표 보기 | `GET /metrics` (조회지만 권한 필요) |
| `MEMBER_VIEW` 회원 조회 | `GET /members/**` (개인정보라 조회도 권한 필요, 4.0-5) |
| `PUSH_SEND` 알림 보내기 | `/push/**` (미리보기·보내기·보낸 목록, 조회도 권한 필요, 4.0-6) |
| (루트만) | `/accounts/**`, `/audit-logs` (조회도 루트만) |

- 위에 없는 조회(GET)는 로그인한 관리자 모두 가능 (작품 목록, 그래프, 검증 결과 등)
- 권한이 없으면 403 `ACCESS_DENIED`. 프론트는 권한 없는 메뉴·버튼을 숨기지만, 막는 것은 서버

```
GET  /api/admin/me
→ {"username": "kim", "root": false, "permissions": ["STORY_EDIT"], "passwordChangeRequired": false, "twoFactorEnabled": true}

GET  /api/admin/accounts
→ [{"id": 1, "username": "kim", "enabled": true, "permissions": ["STORY_EDIT", "EPISODE_PUBLISH"],
    "passwordChangeRequired": false, "twoFactorEnabled": false, "lastLoginAt": "2026-12-06T10:00:00", "createdAt": "2026-12-06T09:00:00"}]

POST /api/admin/accounts  {"username": "kim", "permissions": ["STORY_EDIT"]}
→ 201 {"account": {...목록 한 줄과 같음}, "temporaryPassword": "x7Kp-..."}

PATCH /api/admin/accounts/{id}              {"enabled": false} → 204
PUT   /api/admin/accounts/{id}/permissions  {"permissions": ["STORY_EDIT", "GENRE_MANAGE"]} → 204
POST  /api/admin/accounts/{id}/password-reset → 200 {"temporaryPassword": "..."}
POST  /api/admin/accounts/{id}/2fa-reset      → 204 (그 관리자의 2단계 인증을 끔, 4.0-7)
PUT   /api/admin/me/password  {"currentPassword": "...", "newPassword": "..."} → 204
```
- **임시 비밀번호**: 서버가 만들어(추측하기 어려운 랜덤 16자) 응답에 **한 번만** 보여줌. DB에는 해시만. 이 비밀번호로 로그인하면 `passwordChangeRequired: true`이고, 바꾸기 전에는 다른 API가 403 `PASSWORD_CHANGE_REQUIRED`
- **새 비밀번호 규칙**: 12자 이상, 72바이트 이하(BCrypt 한도), 현재 비밀번호와 달라야 함. 바꾸면 그 관리자의 다른 세션은 끊기고 지금 세션은 유지
- **아이디**: 영문 소문자·숫자·`.`·`_`·`-` 3~30자. 루트 아이디와 같을 수 없음 (409 `ADMIN_USERNAME_DUPLICATE`)
- 루트는 비밀번호를 API로 바꿀 수 없음 (환경 변수를 바꿔 다시 배포)
- **로그인 잠금**: 아이디별로 5번 연속 실패하면 그 아이디만 15분 잠금. 없는 아이디도 똑같이 세고 똑같이 잠금 (응답 차이로 아이디가 있는지 알 수 없게)

### 4.0-4 수정 이력 — `GET /api/admin/audit-logs` (루트 전용)
관리자 API의 **바꾸는 요청(POST·PUT·PATCH·DELETE)을 성공·실패 모두** 남깁니다. 로그인 성공·실패와 로그아웃도 남깁니다. 기능마다 넣지 않고 공통 필터 한 곳에서 남겨, API가 늘어나도 빠지지 않습니다.

```
GET /api/admin/audit-logs?actor=kim&beforeId=1200&size=50
→ {
  "items": [
    {"id": 1199, "actor": "kim", "root": false, "method": "PATCH", "path": "/api/admin/scenes/301",
     "status": 204, "requestBody": {"code": "S1", "dialogue": [...]}, "ip": "203.0.113.7", "createdAt": "2026-12-06T10:03:12"}
  ],
  "nextBeforeId": 1150
}
```
- 최신순. `beforeId`보다 작은 id만 (다음 페이지는 `nextBeforeId`, 없으면 null). `size` 기본 50, 최대 100. `actor`로 거르기
- 남기지 않는 것: 조회(GET), 로그인하지 않은 요청(로그인 시도는 남김). 로그인 시도의 `actor`는 입력한 아이디
- 예외: **회원 조회(`/members/**`)는 GET도 남김** (4.0-5). 개인정보를 본 일이라 누가 언제 어느 회원을 봤는지(`path`에 회원번호) 남김. 권한이 없어 403이 난 시도도 남음. 주소는 디코딩해서 판단(`%6Dembers`처럼 인코딩해 피해 가지 못하게)
- `requestBody`의 비밀번호 필드(`password`, `currentPassword`, `newPassword`)와 2단계 인증 숫자·복구 코드(`oneTimeCode`)는 `"***"`로 바꿔 저장. 응답의 임시 비밀번호는 저장하지 않음
- 바꾸기 전 값은 남기지 않음: 같은 대상의 앞선 기록을 따라가면 알 수 있음 (Notion T-14)
- `ip`는 요청을 보낸 주소. 배포하면 nginx(2단계는 CloudFront)를 거쳐 오므로, 앞단이 덮어쓴 `X-Forwarded-For`만 믿음 ([architecture.md](architecture.md) 실제 IP, 브라우저가 보낸 값을 그대로 믿으면 위조 가능)
- **보관 기간** (Notion T-14, 2026-12-06): DB에 쌓다가 **1년에 한 번** 지난해 이전 기록을 gzip으로 묶어 S3(보관 등급)에 옮기고 DB에서 지움 → DB에는 1~2년치, 이 화면에서 바로 조회. S3 파일은 올린 날부터 **5년 뒤 자동 삭제**(수명 주기 규칙, 1단계는 R2·2단계는 S3). IP가 개인정보라 끝없이 두지 않음
  - 구현 (`AuditLogArchiver`, `AuditLogArchiveScheduler`): **매년 1월 2일 04:00(한국 시간)**. 2027-01-02에 돌면 2025년까지를 옮기고 2026년은 DB에 남김
  - 파일: `audit-logs/{연도}.jsonl.gz`, 한 줄에 기록 하나(JSON Lines: id, adminId, actor, root, method, path, status, requestBody, ip, createdAt). 1000건씩 읽어서 기록이 많아도 메모리를 적게 씀
  - 순서는 **파일 만들기 → 올리기 → 성공하면 지우기**. 올리기가 실패하면 아무것도 지우지 않고 에러 로그만 남김. 지우기 전에 서버가 멈춰도 다음 실행이 같은 key에 다시 올리고(덮어씀) 지우므로 기록이 사라지지 않음
  - 저장소가 설정되지 않은 서버(로컬 개발)는 건너뜀
  - 5년 자동 삭제는 코드가 아니라 버킷의 수명 주기 규칙(`audit-logs/` 앞부분, 5년)으로 배포 때 설정 ⏳
  - 옮기는 작업은 S3가 필요해 배포 준비 때 만듦 ⏳

### 4.0-5 회원 조회 — `GET /api/admin/members/{id}` (`MEMBER_VIEW`)
회원 문의(포인트가 안 들어왔어요, 탈퇴가 됐나요 등)를 DB에 직접 들어가지 않고 처리하려고 둠 (2026-12-24). **보기만** 함: 포인트 지급·회수는 사고가 나기 쉬워 필요해질 때 따로 만듦.

```
GET /api/admin/members/12
→ {"id": 12, "provider": "KAKAO",
   "joinedAt": "...", "lastLoginAt": "...",
   "agreements": {"terms": "...", "privacy": "...", "age": "..."},
   "points": {"balance": 100, "expiring": [], "history": [{"id": 3, "reason": "ATTENDANCE", "amount": 100, "balanceAfter": 100, "expiresAt": null, "createdAt": "..."}]},
   "attendance": [{"date": "2026-12-07", "streak": 7, "reward": 100}]}
```
- 찾는 값은 **회원번호(`member.id`)** 하나: 이름·이메일·전화번호를 받지 않음. 회원은 내 계정 › 로그인·동의 내역에서 번호를 보고 문의 때 알려 줌 (3.15 `memberId`)
- **로그인 식별자(카카오 회원번호·구글 sub)는 가린 형태로도 내보내지 않음** (2026-12-24, 처음엔 앞 3글자 마스킹이었다가 뺌): 문의 처리에 쓸 데가 없음. 우리 서비스만으로는 누구인지 모르지만 카카오·구글 정보와 합치면 알아볼 수 있는 개인정보이고, 카카오 회원번호는 어드민 키와 함께 연결 끊기(3.11)에 쓰는 값. 대표 방문자 UUID도 내보내지 않음
- `points`: 내 포인트(3.19)와 같은 계산(잔액·소멸 예정·최근 50줄), `attendance`: 최근 30번 (최신순)
- 권한: `MEMBER_VIEW`가 있는 관리자와 루트. 작품 편집 등 다른 권한으로는 403 (일반 조회는 로그인한 관리자 모두 되지만 회원 정보는 아님)
- **조회 기록**: 수정 이력(4.0-4)에 GET도 남김. 없는 회원번호(404)·권한 없음(403)도 남음
- 없는(탈퇴·1년 미사용으로 지워진) 회원은 404 `MEMBER_NOT_FOUND`
- 회원번호는 본인 확인이 아님(남의 번호를 대거나 잘못 적을 수 있음) → 답장에 계정 정보를 적지 않는 등 운영 원칙은 [compliance.md](../01-planning/compliance.md) 20번 "문의 처리 운영 원칙"

### 4.0-6 알림 보내기 — `/api/admin/push` (`PUSH_SEND`, 2026-12-24, [web-push.md](web-push.md))
관리자는 종류·본문·열 화면만 씀. 제목과 `(광고)`·수신거부 안내는 서버가 붙임 (빠뜨릴 수 없게)

```
POST /api/admin/push/preview     {"kind": "NEW_STORY", "text": "새 작품 「클로버 찾아요」가 나왔어요", "url": "/stories/6"}
→ 200 {"title": "(광고) 다음 컷은 네가", "body": "새 작품 「클로버 찾아요」가 나왔어요\n수신거부: 내 계정 › 설정 › 알림",
       "targets": 120, "quietHours": false}

POST /api/admin/push/broadcasts  (같은 본문)
→ 201 {"targets": 120, "sent": 117, "gone": 2, "failed": 1}

GET  /api/admin/push/broadcasts  → 최근 20건
→ [{"id": 3, "kind": "NEW_STORY", "title": "...", "body": "...", "url": "/stories/6", "sentBy": "kim",
    "targets": 120, "sent": 117, "gone": 2, "failed": 1, "createdAt": "..."}]
```
- `kind`: `NEW_STORY`(광고성, 그 종류를 켜고 동의한 구독만) / `NOTICE`(정보성, 공지를 켠 구독). `ATTENDANCE`는 매일 20:00 자동이라 400
- `text` 120자까지, `url`은 우리 사이트 경로(`/`로 시작, `//`·`/\`로 시작하면 안 됨)만
- 광고성을 밤 9시~아침 8시(한국 시간)에 보내면 409 `PUSH_QUIET_HOURS`. 미리보기는 `quietHours: true`로 알려 줌
- 결과: `sent` 성공(200·201·202), `gone` 푸시 서비스가 만료를 알림(404·410, 그 구독을 지움), `failed` 그 밖(429·5xx·연결 실패). 실패를 다시 보내지는 않음
- 보낸 요청은 수정 이력(4.0-4)에도 남음. 보낸 알림은 `push_broadcast`에 실제 제목·본문·결과 수와 함께 남김 (출석 리마인더는 `sentBy: "system"`)

### 4.0-7 2단계 인증 — `/api/admin/me/2fa` (2026-12-31)
비밀번호 다음에 인증 앱(Google Authenticator 등)의 6자리 숫자까지 맞아야 로그인됨. 관리자마다 켜고 끔(루트 포함)

```
로그인
POST /api/admin/login       {"username", "password"} → 200 {"twoFactorRequired": true}   (아직 로그인 아님)
POST /api/admin/login/2fa   {"oneTimeCode": "123456"} → 204   (복구 코드도 됨)

켜기·끄기 (로그인한 본인만)
POST /api/admin/me/2fa/setup    {"password"}                → {"secret": "GEZD...", "otpauthUri": "otpauth://totp/..."}
POST /api/admin/me/2fa/enable   {"oneTimeCode": "123456"}   → {"recoveryCodes": ["ABCD-EFGH-IJKL-MNOP", ...10개]}
POST /api/admin/me/2fa/disable  {"password", "oneTimeCode"} → 204
```
- 방식은 TOTP(RFC 6238, SHA-1·30초·6자리): 서버와 앱이 같은 비밀값과 시각으로 숫자를 각자 계산. 문자 발송이 없어 비용이 없음. HMAC 한 번이라 서버는 라이브러리 없이 JDK로 만들고 RFC 예시 값으로 확인
- 비밀번호만 맞은 상태는 세션에 5분만 둠. 지나면 409 `LOGIN_NOT_PENDING`. 이 상태로는 다른 관리자 API가 모두 401
- 앞뒤 30초까지 받음(휴대폰 시계 차이). **한 번 쓴 숫자는 다시 못 씀**
- 틀린 숫자는 비밀번호 실패와 **같은 횟수로** 셈(5번 → 15분 잠금). 비밀번호를 다시 넣어도 횟수가 지워지지 않음
- `setup`은 저장하지 않고, 앱의 숫자를 확인한 `enable` 때 저장 (잘못 등록해 잠기는 일이 없게)
- 복구 코드는 `enable` 응답에 **한 번만**. 하나씩 한 번만 쓸 수 있고, 새로 받으려면 껐다 켬
- 휴대폰과 복구 코드를 모두 잃으면: 관리자는 루트가 `2fa-reset`, 루트는 서버에서 직접 ([deploy.md](../03-implementation/deploy.md) 운영)
- 서버에 `ADMIN_TWO_FACTOR_KEY`가 없으면 켤 수 없음. 켠 뒤에 키가 사라져도 비밀번호만으로 열어 주지 않음

### 4.0-1 장르 관리
```
GET    /api/admin/genres        → [{"id": 1, "code": "ROMANCE", "name": "로맨스", "sortOrder": 1, "storyCount": 1}]
POST   /api/admin/genres        {"code": "SPORTS", "name": "스포츠", "sortOrder": 9} → 201
PATCH  /api/admin/genres/{id}   {"name": "...", "sortOrder": 0} → 204
DELETE /api/admin/genres/{id}   → 204, 작품이 쓰면 409 GENRE_IN_USE
```
- `storyCount`는 DRAFT 작품까지 셈 (0이어야 삭제 가능). 사용자 장르 목록(3.1)은 공개 작품만 셈
- `code`는 영문 대문자와 `_` 2~30자, **만든 뒤 바꿀 수 없음**: 사용자 API 필터(`?genre=ROMANCE`)와 화면 테마가 code 기준
- 같은 code는 409 `GENRE_CODE_DUPLICATE` (동시에 만들어도 DB 유니크 제약이 막음)

### 4.0-2 작품·회차 관리
```
GET   /api/admin/stories        → [{"id", "title", "status", "primaryGenreCode", "genreCodes", "episodeCount", "publishedEpisodeCount", "updatedAt"}]
POST  /api/admin/stories        {"title", "logline", "primaryGenreCode": "MYSTERY", "genreCodes": ["COMEDY"]} → 201 상세
GET   /api/admin/stories/{id}   → {"id", "title", "logline", "status", "featured", "primaryGenreCode", "genreCodes", "episodes": [{"id", "episodeNo", "title", "status", "publishedAt"}]}
PATCH /api/admin/stories/{id}   POST와 같은 본문 (화면 값을 통째로) → 204
POST  /api/admin/stories/{id}/episodes  {"title": "2화"} → 201 {"id", "episodeNo": 2, "title", "status": "DRAFT", "publishedAt": null}
PATCH /api/admin/episodes/{id}  {"title": "..."} → 204
POST  /api/admin/stories/{id}/hide  → 204   (PUBLISHED → HIDDEN)
POST  /api/admin/stories/{id}/show  → 204   (HIDDEN → PUBLISHED)
POST  /api/admin/stories/{id}/feature    → 204   (홈 대표로, 공개 중인 작품만)
POST  /api/admin/stories/{id}/unfeature  → 204
```
- 새 작품·회차는 `DRAFT` (사용자에게 404). 공개는 그래프 검증을 통과한 회차의 공개 API로만 (4.2)
- 대표 장르는 `genreCodes`에 없어도 태그에 자동으로 들어감. 없는 장르는 400 `"없는 장르: NOPE, ZZZ"`
- **회차 번호는 요청으로 받지 않음**: 서버가 마지막 번호 + 1. 동시에 만들어 번호가 겹치면 DB 유니크 제약이 막고 409 `CONCURRENT_EDIT`
- 목록은 DRAFT 포함, 쿼리 2번 (작품 + 회차 수 GROUP BY)
- 작품 표지: 본문에 `coverKey` (`covers/이름.webp|png|jpg`, 4.3 key 형식). 상세 응답에 `coverKey`, `coverUrl`
- 작품은 첫 회차가 공개될 때 같이 공개됨 (4.2)
- **작품 비공개(HIDDEN)**: 공개한 작품을 사용자 화면에서 내림. 사용자 조회(목록·상세·장르 수·보관함·엔딩 도감·플레이 시작)는 모두 작품 `status = PUBLISHED`로 거르므로 같이 빠짐(404). 회차 상태·플레이 기록·엔딩 도감 기록은 그대로라 다시 공개하면 이어짐. 비공개 중에 새 회차를 공개해도 작품은 비공개 그대로. 상태가 맞지 않으면 409 `STORY_STATUS_CONFLICT`. 이미 시작한 세션의 선택은 막지 않음
- **홈 대표(featured, 2026-12-13)**: 홈 맨 위 큰 카드에 나올 작품을 관리자가 고름. 한 번에 하나라 지정하면 다른 작품의 지정을 먼저 지움(`story.featured_at`). 공개(PUBLISHED) 중인 작품만, 아니면 409 `STORY_STATUS_CONFLICT`. 비공개하면 지정도 풀리고 다시 공개해도 돌아오지 않음. 지정한 작품이 없으면 홈은 최신작이 큰 카드

### 4.1 그래프 조회 — `GET /api/admin/episodes/{id}/graph`

```json
{
  "episodeId": 2,
  "storyId": 1,
  "storyTitle": "정전 3분",
  "episodeNo": 1,
  "title": "1화",
  "status": "DRAFT",
  "startSceneId": 301,
  "scenes": [
    { "id": 301, "code": "S1", "summary": "정전 3분, 사라진 노트북",
      "dialogue": [{"speaker": "민지", "text": "…", "mediaKey": null, "mediaUrl": null, "audioKey": null, "audioUrl": null}],
      "mediaKey": "…", "mediaUrl": "…", "mediaType": "IMAGE", "nextSceneId": null,
      "isEnding": false, "endingTitle": null, "endingHint": null, "endingResult": null, "isHiddenEnding": false },
    { "id": 310, "code": "E4", "summary": "노트북은 처음부터", "dialogue": [], "mediaKey": null, "mediaUrl": null,
      "mediaType": null, "nextSceneId": null, "isEnding": true, "endingTitle": "…", "endingHint": "…",
      "endingResult": "CORRECT", "isHiddenEnding": true }
  ],
  "choices": [
    { "id": 401, "fromSceneId": 301, "toSceneId": 302, "choiceKey": "A", "label": "거실", "sortOrder": 1 }
  ]
}
```
쿼리 3번(회차+작품 fetch join, 장면, 선택지). 작품 제목·회차 번호는 에디터 위쪽 경로 표시용.

**장면 추가·수정** (`POST /episodes/{id}/scenes`, `PATCH /scenes/{id}`): 에디터 화면 값을 통째로 보냅니다.
```json
{ "code": "S2-A", "summary": "…", "dialogue": [{"speaker": "민지", "text": "…"}], "nextSceneId": 303,
  "ending": null }
// 엔딩 장면: "ending": {"title": "…", "hint": "…", "result": "CORRECT", "hidden": false, "episodeEnd": false}
```
- `ending.episodeEnd` (P-22): 회차 결말(다음 화에 계속)이면 true. 보내지 않으면 false(최종 엔딩). 구조라 공개 뒤에는 못 바꿈
- `code`: 영문 대문자·숫자·`-` 20자까지, 회차 안에서 중복이면 409 `SCENE_CODE_DUPLICATE`
- `nextSceneId`: 선택지 없이 자동으로 넘어갈 장면. **같은 회차의 장면만** (다른 회차면 400 `SCENE_NOT_IN_EPISODE`, 선택지 연결·시작 장면도 같음)
- 대사는 50줄, 한 줄 500자까지. 서버는 받은 글자를 그대로 저장하고 JSON으로만 돌려줌 (HTML 이스케이프는 화면에서, security.md 11번)
- `mediaKey`: `scenes/이름.webp|png|jpg|mp4` 형식만 (4.3). 이미지·영상 종류는 확장자로 서버가 정함 (`.mp4` → VIDEO). 미디어는 문구처럼 공개 뒤에도 바꿀 수 있음
- 대사 줄의 `mediaKey`(선택): 이 줄부터 바꿔 보여줄 그림. `scenes/이름.webp|png|jpg`, **이미지만**(영상·다른 폴더는 400 `INVALID_REQUEST`). 공개 뒤에도 바꿀 수 있음. 에디터 대사 칸에서는 `[scenes/이름.webp]`만 있는 줄로 적고 "대사에 그림 넣기"로 올리면 커서가 있는 대사 앞에 들어감
- 대사 줄의 `audioKey`(선택, 2026-12-13): 이 줄의 음성. `scenes/이름.m4a|mp3`만(다른 형식·폴더는 400 `INVALID_REQUEST`). 공개 뒤에도 바꿀 수 있음(미디어). 에디터에서는 `[scenes/이름.m4a]` 줄로 적고 "대사에 음성 넣기"로 올림 (그림 줄과 같은 방식, 확장자로 구분)
- 대사 줄의 `effect`(선택, 2026-12-31): `CUT`·`ALERT`·`STAMP`·`TITLE`·`SEARCH`(3.7과 같음). 다른 값은 400. 공개 뒤에도 바꿀 수 있음(문구). 에디터에서는 줄 앞에 `[그림만]`·`[알림]`·`[큰글자]`·`[제목]`·`[검색]`을 붙임 (예: `[알림] 지은: 야 나 차였어`)
- 장면을 지우면 연결된 선택지(나가는 것·들어오는 것), 이 장면으로 자동 진행하던 연결, 시작 장면 지정, 다음 화 연결(4.1-2, 이 장면이 앞 화 결말이거나 시작 장면인 것)을 같이 정리

**선택지 글자·순서는 서버가 매김**: 추가하면 다음 글자(A → B → C)와 맨 뒤 순서. 지우거나 순서를 바꾸면 남은 선택지를 A, 1부터 다시 매김. 순서 변경은 장면의 선택지 id를 빠짐없이 원하는 순서로 보냄

노드 좌표는 저장하지 않고 프론트가 자동 배치합니다. (장면이 10개 안팎이라 충분)

**공개된 회차는 문구와 미디어만 수정할 수 있습니다.** 이미 쌓인 선택 기록과 통계가 실제 그래프와 어긋나지 않게 하려는 규칙입니다. ([ERD](erd.md) 설계 메모)

| 공개 뒤에도 가능 (문구) | 409 `EPISODE_PUBLISHED` (구조) |
|---|---|
| 대사, 장면 요약, 엔딩 제목·힌트, 선택지 문구 | 장면·선택지 추가/삭제, 장면 번호, 자동 진행 대상, 엔딩 여부·판정·숨김·회차 결말, 선택지 연결 대상·순서, 시작 장면, 다음 화 연결(4.1-2) |

장면 수정은 화면 값을 통째로 받으므로, 서버가 지금 값과 비교해 구조가 그대로면 문구만 반영합니다. 에디터는 공개 여부와 관계없이 같은 방식으로 저장하면 됩니다.

구조를 바꾸는 편집은 회차 행을 잠그고(`SELECT … FOR UPDATE`) 합니다. 공개(4.2)도 같은 행을 잠가서, 공개 검증 중에 다른 탭에서 그래프를 바꿔 검증한 그래프와 공개된 그래프가 달라지는 일을 막습니다.

### 4.1-1 조사 장면 저장 — `PUT /api/admin/scenes/{id}/investigation`
장면의 단서 목록과 자물쇠를 통째로 보냅니다(장면 수정과 같은 방식). 그래프 조회(4.1)의 장면에 `hotspots`, `lock`(정답 포함)을 같이 내립니다. 권한 `STORY_EDIT`.
```json
{ "hotspots": [ { "label": "사진 액자", "x": 62.5, "y": 30.0, "width": 14.0, "height": 10.0, "mediaKey": null, "text": "…" } ],
  "lock": { "answerType": "DIGITS", "answer": "7211", "prompt": "금고 비밀번호 4자리",
            "x": 40.0, "y": 20.0, "width": 18.0, "height": 12.0, "hints": ["…"] } }
```
- 공개 뒤에도 단서·자물쇠 내용은 고칠 수 있음. 자물쇠를 붙이거나 떼면 409 `EPISODE_PUBLISHED` (플레이 흐름이 바뀜)
- 좌표는 그림 기준 % (0~100). 영역이 그림 밖이면(x + 너비 > 100 등) 400. 단서 20개, 힌트 5개, 정답 30자까지
- 확대 그림 `mediaKey`는 `scenes/이름.webp|png|jpg`(이미지만). 숫자 자물쇠 정답에 숫자 외 글자가 있으면 400
- 자물쇠를 떼려면 `"lock": null`, 단서를 모두 지우려면 `"hotspots": []`

### 4.1-2 다음 화 시작 장면 연결 — `GET·PUT /api/admin/episodes/{id}/entries`
2화부터: 앞 화의 **회차 결말**마다 이 회차의 어느 장면에서 시작할지 정합니다 (P-22, `episode_entry`). 권한 `STORY_EDIT`. 에디터에서는 2화부터 검증 패널 아래 "앞 화에서 이어지기"
```json
// GET 200 — 앞 화의 회차 결말과 지금 연결된 시작 장면 (없으면 null). 1화는 "prevEpisode": null, "endings": []
{ "prevEpisode": { "id": 11, "episodeNo": 1, "title": "1화", "status": "PUBLISHED" },
  "endings": [ { "sceneId": 105, "code": "E1", "title": "범인을 놓쳤다", "startSceneId": 201 },
               { "sceneId": 106, "code": "E2", "title": "단서를 챙겼다", "startSceneId": null } ] }
// PUT — 통째로 바꿈. 204
{ "entries": [ { "prevEndSceneId": 105, "startSceneId": 201 }, { "prevEndSceneId": 106, "startSceneId": 202 } ] }
```
- 앞 결말은 **바로 앞 화의 회차 결말**만, 시작 장면은 **이 회차의 장면**만 (아니면 400 `SCENE_NOT_IN_EPISODE`, id만 바꿔 다른 작품의 장면을 잇지 못하게). 같은 결말을 두 번 보내면 400. 여러 결말이 같은 시작 장면을 가리키는 것은 됨
- 공개된 회차는 409 `EPISODE_PUBLISHED` (구조). 1화에 PUT하면 400
- 회차 행을 잠그고(`FOR UPDATE`) 지운 뒤 다시 넣음 (그래프 편집과 같은 잠금)

### 4.2 그래프 검증 — `GET /api/admin/episodes/{id}/validation`
저장할 때마다 에디터가 호출해 하단 패널에 보여줍니다. 쿼리는 회차 + 3번(장면 정보, 도달 가능 장면, 경로 요약), 2화부터는 다음 화 연결 확인에 2~3번 더(연결, 앞 화, 앞 화 결말).

```json
{
  "valid": false,
  "checks": [
    { "rule": "ALL_REACHABLE",       "passed": true,  "detail": "10 / 10 장면 도달 가능" },
    { "rule": "ALL_PATHS_END",       "passed": true,  "detail": "경로 4개, 순환 없음" },
    { "rule": "CHOICE_COUNT_EQUAL",  "passed": true,  "detail": "플레이어당 선택 min 3 · max 3" },
    { "rule": "MEDIA_PRESENT",       "passed": false, "detail": "E4 장면에 미디어 없음" }
  ]
}
```

| 규칙 | 확인 내용 | 방법 |
|---|---|---|
| `ALL_REACHABLE` | 시작 장면에서 모든 장면에 갈 수 있다 | MySQL 재귀 CTE (T-04) |
| `ALL_PATHS_END` | 막다른 장면 없이 모든 경로가 엔딩에서 끝나고, 순환이 없다. 비엔딩 장면은 선택지 또는 `next_scene_id` 중 하나만 있다 | 선택지·다음 장면 없는 비엔딩 장면 조회 + 재귀 CTE 깊이 제한 |
| `CHOICE_COUNT_EQUAL` | 어느 경로든 선택 횟수가 같다 (기획 규칙: 1화 3회) | 재귀 CTE로 경로별 깊이 계산 |
| `MEDIA_PRESENT` | 모든 장면에 이미지·영상이 있다 | `media_key IS NULL` 조회 |
| `LOCK_HAS_NEXT` | 자물쇠 장면은 `next_scene_id`가 있고 선택지·엔딩이 아님 | 조사 장면 ([investigation.md](investigation.md) 8장) |
| `HOTSPOT_IN_SAFE_AREA` | 단서·자물쇠 영역이 x 10~90%, y + 높이 ≤ 86% | 휴대폰에서 그림 좌우가 잘려도 보이게 |
| `LOCK_HAS_HINT` | 자물쇠마다 힌트 1개 이상 | 조사 장면 세 규칙은 단서·자물쇠가 있는 회차에만 붙음 |
| `ENTRIES_CONNECTED` | 2화부터: 앞 화가 공개돼 있고, 앞 화의 회차 결말이 1개 이상이고, 결말마다 이 회차의 시작 장면이 연결돼 있다 (P-22) | `episode_entry` 조회. 앞 화가 모두 최종 엔딩이면(단편) 2화를 공개할 수 없음 |

- 간선은 선택지와 자동 진행(`next_scene_id`) 두 종류. 선택 횟수는 선택지만 셈
- 출발점: 1화는 회차의 시작 장면. **2화부터는 연결된 시작 장면들**(4.1-2)에서 같이 출발 → 결말마다 다른 장면에서 시작해도 모두 도달·선택 횟수 검사에 들어감. 연결이 하나도 없으면 회차의 시작 장면
- 도달 가능: 재귀 CTE를 `UNION`(중복 제거)으로 → 순환이 있어도 끝남
- 경로: 재귀 CTE를 `UNION ALL`로 펼쳐 엔딩까지의 선택 횟수를 셈. 순환이 없으면 경로 길이는 장면 수 − 1을 넘지 못하므로 **깊이가 장면 수에 닿으면 순환**으로 판단하고 멈춤 (MySQL 재귀 깊이 제한 1000에 걸려 쿼리가 실패하지 않게)
- 경로 수는 선택지 수의 거듭제곱(선택 3회 × 2개 = 8)이라, 기획 규모에서는 펼쳐도 부담이 없음
- 실패 `detail` 예: `도달할 수 없는 장면: S9`, `막다른 장면 S9 / 순환이 있음`, `플레이어당 선택 min 1 · max 2`, `미디어 없는 장면: E4`

### 4.2-1 공개 — `POST /api/admin/episodes/{id}/publish`
```json
// 200 OK
{ "episodeId": 2, "status": "PUBLISHED", "publishedAt": "2026-12-05T15:00:00", "choiceCount": 3, "endingCount": 4 }

// 409: 검증 실패. checks는 4.2와 같은 형식
{ "status": 409, "code": "GRAPH_INVALID", "detail": "그래프 검증을 통과하지 못해 공개할 수 없습니다.",
  "checks": [{ "rule": "MEDIA_PRESENT", "passed": false, "detail": "미디어 없는 장면: E4" }, …] }
```
- 회차 행을 잠그고(`FOR UPDATE`, 구조 편집과 같은 잠금) 검증 → 공개. 잠금을 잡은 채 검증하므로 검증한 그래프가 그대로 공개됨 ([구현 노트](../03-implementation/publish-lock.md))
- 검증 결과의 선택 횟수·엔딩 수를 회차에 저장 (`choice_count`, `ending_count`, V3)
- 첫 회차가 공개되면 작품도 공개. 이미 공개된 회차는 409 `EPISODE_PUBLISHED`

### 4.3 미디어 업로드 — `POST /api/admin/media/presigned-url`
브라우저가 S3(1단계는 S3 API를 따르는 R2)에 직접 올리고, 서버는 URL만 발급합니다. → 큰 영상 파일이 API 서버를 거치지 않습니다.

```json
// Request: 파일 이름은 받지 않음
{ "purpose": "SCENE", "contentType": "image/webp", "size": 183204 }

// 200 OK
{ "uploadUrl": "https://(버킷 주소)/scenes/7c1e…webp?X-Amz-Algorithm=…&X-Amz-Expires=300&X-Amz-SignedHeaders=content-length;content-type;host&…",
  "mediaKey": "scenes/7c1e….webp", "expiresIn": 300 }
```

1. 브라우저가 `uploadUrl`로 `PUT` (헤더 `Content-Type`은 요청 때 값 그대로, 크기는 브라우저가 파일 크기로 보냄). 관리자 쿠키·CSRF는 붙이지 않음(저장소로 가는 요청)
2. 장면·작품을 저장할 때 `mediaKey`를 보냄 (`PATCH /scenes/{id}`, `PATCH /stories/{id}`의 `coverKey`)

| `purpose` | 허용 형식 → 확장자 | 크기 한도 |
|---|---|---|
| `SCENE` | `image/webp`·`image/png`·`image/jpeg` → webp·png·jpg, `video/mp4` → mp4, `audio/mp4`·`audio/x-m4a` → m4a, `audio/mpeg` → mp3 (대사 음성, 2026-12-13) | 이미지·음성 5MB, 영상 50MB |
| `COVER` | 이미지 3가지만 | 5MB |

- **형식과 크기를 서명에 넣음**: 다른 형식이나 다른 크기로 올리면 저장소가 서명 불일치로 거절. 한도는 처음 값이라 실제 컷 크기를 보고 조정 (`app.storage.max-*-bytes`)
- URL은 5분 뒤 만료. 서명은 서버 안에서 계산만 하고 저장소에 요청을 보내지 않음
- 저장소가 설정되지 않은 서버(로컬 개발)는 503 `STORAGE_NOT_CONFIGURED` → 화면은 key 직접 입력 안내
- 권한: 작품 편집(`STORY_EDIT`)
- 저장소: 1단계 R2, 2단계 S3 — 엔드포인트·버킷·키 환경 변수만 다름 (`STORAGE_ENDPOINT`, `STORAGE_BUCKET`, `STORAGE_REGION`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`). 버킷에 관리자 화면 주소에서 오는 `PUT`을 허용하는 CORS 설정이 필요 (배포 때)

**key 형식** (서버가 만들고, 저장할 때도 이 형식만 받음. 사용자가 보낸 파일 이름을 경로로 쓰지 않음 → security.md 12번)
| 용도 | 형식 |
|---|---|
| 장면 이미지·영상 | `scenes/[a-z0-9-]+.(webp\|png\|jpg\|mp4)` |
| 작품 표지 | `covers/[a-z0-9-]+.(webp\|png\|jpg)` |

## 5. 이 명세로 바뀐 ERD 컬럼

[ERD](erd.md)에 반영했습니다.

| 테이블 | 추가 컬럼 | 이유 |
|---|---|---|
| `story` | `logline`, `cover_key` | 홈·상세 화면 |
| `story` | `primary_genre_id` (`story_genre.is_primary` 대체) | 카드 색을 정하는 대표 장르, DB가 1개를 보장 |
| `scene` | `code` (S1, E2 …), `summary` | 화면·에디터에 표시하는 장면 번호와 한 줄 요약 |
| `scene` | `media_type` (IMAGE, VIDEO) | 플레이 화면에서 재생 방식 결정 |
| `scene` | `ending_title`, `ending_hint`, `ending_result`, `is_hidden_ending` | 엔딩 화면·도감 (현재 `ending_code`만 있음) |
| `scene.dialogue` | `text` → JSON 배열 | 대사 여러 줄. 줄마다 그림 key(`mediaKey`, 선택)를 둘 수 있음 (2026-12-10, 마이그레이션 없음). 음성 key(`audioKey`, 선택, 2026-12-13, 마이그레이션 없음), 연출(`effect`, 선택, 2026-12-31, 마이그레이션 없음) |
| `play_session` | `current_scene_id` | 3.9에서 "현재 장면의 선택지인지" 확인. 없으면 매번 `choice_log` 마지막 줄을 따라가야 함 |
| `visitor` | `first_utm_medium`, `first_utm_campaign` | 릴스별 유입 구분 (KPI 유입 수) |
| `visitor` | `is_bot` (V15) | 로봇이 만든 방문자를 운영 지표에서 뺌 (3.1) |
| `choice` | `choice_key` (A, B) | 선택 버튼의 A/B 표시 |
| `scene` | `hotspots`, `scene_lock` (JSON, V9) | 조사 장면의 단서·자물쇠 ([investigation.md](investigation.md)) |
| `scene` | `is_episode_end` (V11) | 회차 결말(다음 화에 계속)과 최종 엔딩 구분 (P-22) |
| `episode_entry` (새 테이블, V11) | `episode_id`, `prev_end_scene_id`(UNIQUE), `start_scene_id` | 앞 화 결말 → 다음 화 시작 장면 (3.7, 4.1-2) |
| `play_session` | `prev_session_id` (V11) | 다음 화 세션이 이어받은 앞 화 세션 |
| `attendance` (새 테이블, V13) | 회원별 출석일·연속 일수·받은 포인트, PK `(member_id, attend_date)` | 출석 (3.20, erd.md "출석") |
| `episode_purchase` (새 테이블, V16) | 회원이 연 유료 회차·쓴 포인트, PK `(member_id, episode_id)` | 회차 열기 (3.22, erd.md "회차 열기") |
| `point_account`, `point_ledger` (새 테이블, V12) | 회원별 잔액 / 적립·사용·소멸 원장 (`reason`, `amount`, `balance_after`, `remaining`, `expires_at`, `ref_key`) | 포인트 (3.19, erd.md "포인트") |
| `push_subscription`, `push_broadcast` (새 테이블, V14) | 기기별 푸시 주소·브라우저 키·받을 종류·광고 동의 시각 / 보낸 알림과 결과 수 | 웹 푸시 (3.21, 4.0-6, erd.md "알림") |
| `member` (새 테이블, V7) | `provider`, `provider_user_id`, `visitor_id`(대표 방문자), 동의 시각 3개, `last_login_at` | 회원 로그인 (3.12~3.15) |

## 6. 결정 사항
- **다시 하기는 처음부터만** (MVP): 엔딩에서 `POST /episodes/{id}/sessions`로 새 세션을 만듭니다. 모든 세션이 시작 장면부터 선택 3회를 다 기록하므로 완주율·재플레이율 계산이 단순합니다. "마지막 선택부터 다시"는 운영 데이터를 보고 검토합니다. (와이어프레임 엔딩 화면의 "선택 3부터 다시" 버튼은 "처음부터 다시"로 바꿉니다.)
- **선택 비율 집계는 1분마다**: `@Scheduled`로 `choice_log`를 `choice_stat`에 반영합니다. 초기 트래픽에서는 부담이 없고, 방금 고른 사람이 느끼는 지연이 짧습니다.
