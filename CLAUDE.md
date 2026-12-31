# CLAUDE.md

이 레포에서 작업할 때 지킬 규칙입니다. 서비스 소개는 [README.md](README.md), 문서 목차는 [docs/README.md](docs/README.md)를 보세요.

## 프로젝트
- **다음 컷은 네가 (your-next-cut)**: 인스타 릴스로 선택지 직전까지 보고, 웹(PWA)에서 직접 골라 진행하는 1인칭 선택형 애니 서비스
- 풀스택 **포트폴리오** 프로젝트입니다. 기획·설계·구현·운영 데이터·개선 과정을 모두 문서로 남깁니다.
- 현재 단계: MVP 사용자 API·관리자 API(로그인·편집·검증·공개) 완료. 프론트 사용자 화면 MVP 완료(홈·작품 상세·플레이·엔딩·엔딩 도감). 관리자 화면 MVP 완료(로그인·작품·회차·장르·계정·이력·그래프 에디터). 관리자 계정·권한·수정 이력 완료(서버·화면), 그래프 에디터 완료(`admin/graph/`). 배포 준비 중(운영 이미지·CI·미디어 업로드·이력 보관·배포 설정 완료, 다음 서버·도메인 계정 준비 후 첫 배포). KPI 지표는 운영 데이터가 생긴 뒤. 조사 장면(그림 속 단서·자물쇠, [investigation.md](docs/02-design/investigation.md)): 서버·플레이·관리자 화면 완료, 예시 방 그림 다음

## 스택
| 영역 | 기술 |
|---|---|
| Backend | Java 25, Spring Boot 4, Spring Data JPA (+ 통계·검증은 직접 SQL) |
| Database | MySQL 8, Flyway |
| Frontend | React, TypeScript, Vite, PWA |
| Infra | Docker, GitHub Actions, nginx. 1단계 AWS Lightsail 서울 2GB(x86) + Cloudflare R2 → 2단계 AWS(EC2·S3·CloudFront). S3 코드는 AWS SDK로 쓰고 엔드포인트만 설정으로 바꿈 ([architecture.md](docs/02-design/architecture.md)) |

## 빌드·실행
- JDK 25, Docker 실행 중이어야 합니다. (로컬 MySQL과 테스트 DB 모두 Docker로 띄움)
- `./gradlew bootRun`: 실행. `compose.yaml`의 MySQL 8.4를 Spring Boot가 자동으로 띄우고 내림 (호스트 포트 3307)
- `./gradlew test`: 테스트. Testcontainers가 MySQL을 띄우고 Flyway 마이그레이션까지 적용
- `./gradlew build`: 빌드 + 테스트
- `docker build -t your-next-cut-api .`: 운영 이미지 (`Dockerfile`, 프로필 `prod` = `application-prod.yml`, 값은 모두 환경 변수). CI(`.github/workflows/ci.yml`)가 PR마다 서버 테스트·프론트 린트/빌드·이미지 빌드를 돌림
- 배포: `deploy/`(서버 compose·nginx·백업)와 `.github/workflows/deploy.yml`(main 머지 뒤 버전 태그 `vX.Y.Z` → 서버 교체). 순서·되돌리기·복원은 [deploy.md](docs/03-implementation/deploy.md). Claude Code에서는 `/deploy` 스킬(`.claude/skills/deploy/SKILL.md`)로 같은 순서를 따름 (머지·태그·서버 명령은 사용자 확인 뒤)
- 동시성 테스트 결과는 Gradle 콘솔이 실패 메시지를 보여주지 않으므로 `build/test-results/test/*.xml`에서 확인. 경합이 실제로 생기는지(안전장치를 빼면 실패하는지)도 한 번 확인
- 여러 스레드가 실제로 커밋해야 하는 동시성 테스트는 `@CommittingIntegrationTest` (롤백 없음, 데이터는 테스트가 직접 지움)
- API 통합 테스트는 `@IntegrationTest`(테스트 패키지 `support`)를 붙임: 컨텍스트·MySQL 컨테이너 공유, 테스트마다 롤백. `QueryCounter`로 API 한 번의 SQL 수를 확인 (N+1 검사)
- 프론트(`frontend/`): Node 20.19+, `npm run dev`(백엔드 8080 먼저 실행, `/api`는 Vite 프록시), `npm run build`(타입 검사 포함), `npm run lint`
- DB 스키마는 `src/main/resources/db/migration`의 Flyway 파일로만 바꿉니다. 적용된 파일은 고치지 않고 새 버전(`V3__...sql`)을 추가합니다. JPA는 `ddl-auto: validate`

## 코드 구조 (`com.yournextcut`)
- 기능(도메인)별 패키지: `genre`, `story`(작품·회차·장면·선택지), `visitor`(방문자, 내 기록 지우기, 1년 쓰지 않은 기록 지우기, 만들 때 User-Agent로 로봇 표시 `BotUserAgent` → `is_bot`, 운영 지표는 로봇 제외), `play`(세션·선택 로그), `event`, `stat`(선택 비율 집계), `ending`(엔딩 도감), `library`(보관함: 나중에 볼 작품·내 플레이 목록), `point`(포인트 원장 `PointLedger`: 회원별 잔액 행을 `FOR UPDATE`로 잠그고 적립·사용·소멸, 같은 일은 UNIQUE `ref_key`로 한 번만. JPA 없이 `JdbcTemplate`, 매일 소멸 배치), `attendance`(출석 체크: 하루 한 번은 PK, 보상 규칙 `AttendanceRule`, 보상은 같은 트랜잭션에서 `PointLedger.earn`), `purchase`(포인트로 유료 회차 열기: PK로 한 번만, 로그인 세션 `MemberSession.memberId` 확인, READ COMMITTED), `admin`(관리자 로그인·계정·권한·수정 이력과 연 1회 보관: `admin.account`, `admin.audit`, 2단계 인증 `admin.twofactor`: TOTP는 라이브러리 없이 JDK로, 비밀값은 `ADMIN_TWO_FACTOR_KEY`로 암호화, 숫자·복구 코드는 조건부 UPDATE로 한 번만), `push`(웹 푸시 알림: 구독 저장, 암호화 `WebPushCrypto`(RFC 8291)·서명 `VapidSigner`(RFC 8292)는 라이브러리 없이 JDK로, 구독 주소는 `PushEndpointPolicy` 허용 목록만(SSRF), 광고성은 동의·`(광고)`·야간 금지, 관리자 보내기 `push.admin`(권한 `PUSH_SEND`), 매일 20시 출석 리마인더. 키가 없으면 기능이 꺼짐, [web-push.md](docs/02-design/web-push.md)), `member`(회원: 카카오·구글 로그인, 가입 동의. 관리자 회원 조회 `member.admin`(권한 `MEMBER_VIEW`, 로그인 식별값은 내보내지 않음, 조회도 이력에 남음). 회원 1명 = 대표 방문자 1개, 로그인 때 기기 기록을 `visitor.VisitorMerger`가 합침, 탈퇴 전 카카오 연결 끊기 `SocialUnlinkService`, 카카오 쪽에서 끊으면 연결 해제 웹훅 `KakaoUnlinkWebhookController`). 관리자 기능은 각 도메인의 `admin` 하위 패키지(`genre.admin`, `story.admin`)에 `Admin*Controller`·`Admin*Service`로 둠
- `global`: 설정, `BaseTimeEntity`(created_at·updated_at Auditing), 에러 처리
- 에러는 `throw new BusinessException(ErrorCode.XXX)`로 던지면 `GlobalExceptionHandler`가 ProblemDetail + `code`로 응답. 새 code는 `ErrorCode`와 [api.md](docs/02-design/api.md) 에러 표에 같이 추가
- 방문자가 필요한 API는 컨트롤러 파라미터에 `@CurrentVisitor UUID visitorId`. `X-Visitor-Id` 헤더를 읽고 등록된 방문자인지 확인함 (없으면 401 `VISITOR_NOT_FOUND`, `required = false`면 null)
- `choice_stat`, `stat_checkpoint`는 직접 SQL로만 다뤄 엔티티가 없음 (T-05)
- `global/config/SecurityConfig`: 필터 체인 2개. ① `/api/auth/**` 회원 OAuth2 로그인(인증 객체를 세션에 저장하지 않음, CSRF 대신 `X-Visitor-Id` 헤더) ② `/api/admin/**`만 관리자 세션 + CSRF로 보호, 나머지는 통과. **새 관리자 API를 만들면 SecurityConfig의 권한 표와 api.md 4.0-3 표에 같이 추가** (빠뜨리면 루트만 쓸 수 있음). `AdminSessionFilter`가 요청마다 계정·권한을 DB에서 다시 읽고, `AdminAuditFilter`가 바꾸는 요청을 모두 이력으로 남김(회원 조회 `/api/admin/members/**`는 GET도)
- 관리자 기능 테스트는 `with(AdminRequests.admin())`(루트 + CSRF) 또는 `AdminRequests.account(id, 아이디, 세션버전)`(DB 관리자, 권한은 DB 값), `AdminLoginGuard.reset()`으로 잠금 상태를 테스트마다 초기화
- 프론트 `frontend/src`: `api/`(fetch 래퍼 `api()`·방문자 UUID·응답 타입), `pages/`(화면 하나에 파일 하나), `components/`, `hooks/useApi`(불러오기·실패·다시 시도), `styles/tokens.css`(Figma 토큰, `data-theme`으로 테마 전환), `admin/`(관리자 화면 전부: `/admin/*`, 지연 로딩으로 따로 묶음, CSRF 토큰은 `admin/api.ts`가 메모리에 두고 틀리면 한 번 다시 받음, 권한에 따라 숨길 때는 `useCan('STORY_EDIT')`). 상태 관리·CSS 라이브러리 없이 React 기본 기능과 CSS 변수만 씀
- 루트 관리자는 환경 변수(`ADMIN_USERNAME`, `ADMIN_PASSWORD_HASH`), 그 아래 관리자는 `admin_account` 테이블 (Notion T-14). 테스트 루트 계정은 `support/AdminTestAccount`

## 작업 규칙

### 브랜치·커밋 ([branch-strategy.md](docs/03-implementation/branch-strategy.md))
- 항상 최신 `dev`에서 `feature/*`, `docs/*`, `fix/*` 브랜치를 만들고 **PR로만** `dev`에 합칩니다. `main`, `dev`에 직접 커밋하지 않습니다.
- 커밋 메시지: `타입: 내용` (feat, fix, docs, refactor, test, chore), 한국어
- 커밋·PR에 `Co-Authored-By: Claude` 같은 Claude 표기를 넣지 않습니다.
- PR은 사용자가 "머지해"라고 할 때만 머지합니다(`gh pr merge`, 머지 커밋). 그 전에는 머지하지 않습니다. 머지된 원격 브랜치는 GitHub가 자동 삭제하고, 로컬 브랜치는 `git branch -d`로 정리합니다.

### 문서
- `docs/`에는 **결과물**(기획서, ERD, API 명세 등)을 둡니다.
- **왜 그렇게 정했는지**는 Notion 근거 문서에 적고, `docs/`에서는 결정 번호로만 참조합니다. (기획 P-xx, 기술 T-xx)
- 정하지 않은 항목은 `[ ]`로 남기고, 추측으로 채우지 않습니다.
- 한 문서를 고치면 연결된 문서도 맞춥니다. (예: API 명세에 필드 추가 → ERD 반영, 화면이 바뀌면 → wireframe.md)
- 설계 화면은 Figma 와이어프레임([wireframe.md](docs/02-design/wireframe.md)에 링크)이 기준입니다.

### 포트폴리오라서 지킬 것
- 면접에서 직접 설명할 수 있는 기술과 구조만 씁니다. 필요 없는 라이브러리·패턴·추상화를 넣지 않습니다.
- 새 기술을 쓰거나 구조를 정할 때는 이유를 한두 줄로 남깁니다. (문서 또는 PR 본문)
- 성과·수치는 실제 운영 데이터가 생긴 뒤에만 적습니다.

### 보안 ([security.md](docs/02-design/security.md))
- 브라우저가 보낸 값은 조작될 수 있다고 봄: **가격·권한·결제 결과·소유자는 서버가 DB 기준으로 정함**. 요청에는 "무엇을 원하는지"만 받음
- id로 조회하면 소유자 확인(남의 세션 403), 비공개 데이터는 404
- 한 번만 되는 것(쿠폰, 출석, 결제 승인)은 if문이 아니라 DB 유니크 제약·조건부 UPDATE로 막음
- SQL은 파라미터 바인딩만, 문자열로 SQL을 만들지 않음. 프론트에서 `dangerouslySetInnerHTML` 쓰지 않음
- 비밀값은 환경 변수·GitHub Secrets에만. 프론트 빌드 변수(`VITE_*`)에는 비밀을 넣지 않음
- 기능을 만들면 security.md에서 해당 항목의 검증 테스트를 같이 작성하고 상태를 갱신

### 정책·접근성 ([compliance.md](docs/01-planning/compliance.md))
- 개인정보는 기능에 꼭 필요한 것만 받음. 새로 받는 항목이 생기면 개인정보처리방침 항목도 같이 갱신
- 선택 비율·도달 비율 등 화면의 숫자는 실제 기록으로만 계산 (가짜 데이터 금지)
- 프론트: 이미지 대체 텍스트, 색상 대비(WCAG AA), 키보드로 조작 가능하게
- 결제 화면(2차): 가격·차감 내역을 숨기지 않고, 기본값으로 유료 옵션을 켜 두지 않음

### 콘텐츠
- 인물·배경·스토리는 모두 창작입니다. 다른 작품의 캐릭터·그림체를 가져오지 않습니다.
- 작품 이미지는 AI 생성이며 README에 표기합니다.

## 핵심 설계 요약
- 스토리는 **장면(노드) + 선택지(간선) 그래프**입니다. 엔딩은 플래그 없이 어떤 경로로 왔는지로 정해집니다.
- 1화 기준 선택 3회, 엔딩 4개, 중간에 한 번 합류하는 구조입니다. 관리자 공개 전에 그래프를 검증합니다(도달 가능성, 순환 없음, 선택 횟수 동일, 미디어 존재).
- 로그인 없이 익명 방문자 UUID(`X-Visitor-Id` 헤더)로 플레이합니다.
- `choice_log`는 추가만 하는 원본, `choice_stat`은 1분마다 집계하는 테이블입니다.
- 2차 범위(회원·유료화, Notion P-13): 1~2화 무료·3화부터 유료(12-16 변경, `Episode.FREE_EPISODE_COUNT`, 포인트 100P로 열기 `purchase` 패키지, 열지 않으면 403), 카카오·구글 로그인은 필요할 때만, 포인트·머니·외부 결제 복합결제. 상세는 [service-plan.md](docs/01-planning/service-plan.md) 8장
- 새 작품부터 회차가 **다음 화로 이어집니다**: 앞 화 결말(`scene.is_episode_end`) → 다음 화 시작 장면(`episode_entry`, Notion P-22, V11). 2화부터 시작 장면은 서버가 내 앞 화 결말로 정함(`PlayService`), 엔딩 도감은 최종 엔딩만. 공개된 1화짜리 6편은 단편
- 장르는 enum이 아니라 `genre` 테이블입니다. 작품과는 N:M이고 대표 장르는 1개입니다.
- 화면 색은 작품의 대표 장르 테마를 따릅니다. (base / romance / mystery)
