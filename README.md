# 다음 컷은 네가 (your-next-cut)

> 골라서 진행하는 1인칭 선택형 애니. 인스타그램 릴스로 선택지 직전까지 보고, 웹에서 직접 골라 이야기를 진행하는 서비스.
> 모든 선택은 데이터로 쌓이고, 그 데이터로 스토리와 서비스를 개선합니다.

**🔗 서비스** [yournextcut.com](https://yournextcut.com) · **📸 인스타그램** [링크 예정] · **📄 기획·기술 선택 근거(Notion)** [P-xx·T-xx 결정 기록](https://zippy-zebu-214.notion.site/42913a2538a7814c8736f59bd6785669)

## 화면

### 플레이

| 홈 | 작품 상세 | 플레이 | 선택 |
|---|---|---|---|
| <img src="docs/assets/screens/1-home.webp" width="200" alt="홈: 장르 칩, 관리자가 고른 대표 작품 큰 카드, 작품 제목 옆 NEW·HOT 표시"> | <img src="docs/assets/screens/2-detail.webp" width="200" alt="작품 상세: 표지, 로그라인, 선택·엔딩 수, 엔딩 슬롯, 시작 버튼"> | <img src="docs/assets/screens/3-play.webp" width="200" alt="플레이: 장면 그림과 하단 대사 카드, 자동 넘김(AUTO) 켜짐과 남은 시간 막대"> | <img src="docs/assets/screens/4-choice.webp" width="200" alt="선택: 다섯 명 중 한 명을 고르는 A~E 선택지"> |

| 선택 결과 | 엔딩 | 엔딩 도감 |
|---|---|---|
| <img src="docs/assets/screens/5-result.webp" width="200" alt="선택 결과: 다른 사람들의 선택 비율, 지나온 경로"> | <img src="docs/assets/screens/6-ending.webp" width="200" alt="엔딩: 엔딩 컷, 엔딩 번호, 마지막 대사, 이 엔딩을 본 비율"> | <img src="docs/assets/screens/7-endings.webp" width="200" alt="엔딩 도감: 본 엔딩은 그림, 못 본 엔딩은 힌트만, 작품별 탭"> |

### 작품마다 다른 플레이 방식

| 대사 음성 · 자동 넘김 | 퀴즈 (근황 맞히기) | 방탈출 조사 장면 | 단서 확대 |
|---|---|---|---|
| <img src="docs/assets/screens/8-voice.webp" width="200" alt="대사 음성: 대사 카드의 소리 켬 버튼과 자동 넘김 버튼"> | <img src="docs/assets/screens/9-quiz.webp" width="200" alt="퀴즈: 인물의 지금 근황을 세 개 중에서 고르기"> | <img src="docs/assets/screens/10-investigation.webp" width="200" alt="방탈출 조사 장면: 그림 속 물건을 눌러 단서 찾기, 단서 수·수첩·힌트·자물쇠"> | <img src="docs/assets/screens/11-clue-zoom.webp" width="200" alt="단서 확대: 누른 물건 쪽으로 그림이 확대되고 아래에 단서 내용"> |

### 관리자

| 스토리 그래프 에디터 · 공개 전 검증 |
|---|
| <img src="docs/assets/screens/admin-1-graph.webp" width="820" alt="관리자 그래프 에디터: 장면과 선택지 그래프, 장면 편집, 공개 전 검증 4가지 통과"> |

| 조사 장면 검증 (단서·자물쇠) | 작품 관리 (비공개 · 홈 대표) |
|---|---|
| <img src="docs/assets/screens/admin-2-investigation.webp" width="400" alt="관리자: 방탈출 작품의 그래프와 자물쇠·단서 영역 검증 7가지"> | <img src="docs/assets/screens/admin-3-story.webp" width="400" alt="관리자 작품 화면: 비공개 전환, 홈 대표 지정·풀기, 작품 정보"> |

로컬 연습 환경(버리는 DB)에 운영 중인 작품 3편(「클로버 찾아요」「근황 맞히기」「자정의 동아리방」)을 옮겨 찍은 화면입니다. 선택 비율·플레이 수·HOT 표시는 로컬에서 테스트로 플레이한 값이라 운영 수치가 아닙니다.

## 프로젝트 흐름

| 단계 | 문서 | 내용 |
|---|---|---|
| 1. 기획 | [docs/01-planning](docs/01-planning) | 서비스 기획서, 스토리 플로우차트, KPI 정의 |
| 2. 설계 | [docs/02-design](docs/02-design) | ERD, API 명세, 화면 설계, 아키텍처 |
| 3. 구현 | [docs/03-implementation](docs/03-implementation) | 주요 구현 포인트, 트러블슈팅 |
| 4. 운영 데이터 | [docs/04-operations](docs/04-operations) | 기간별 KPI 리포트, 쿼리 튜닝 기록 |
| 5. 개선 | [docs/05-improvement](docs/05-improvement) | 데이터 기반 개선 내역과 회고 |

## 기술 스택

| 영역 | 기술 |
|---|---|
| Backend | Java 25, Spring Boot 4, Spring Data JPA |
| Database | MySQL 8, Flyway |
| Frontend | React, TypeScript, Vite, PWA |
| Infra | Docker, GitHub Actions, nginx / 1단계: AWS Lightsail 서울(2GB, 월 $12) + Cloudflare(DNS·HTTPS) + R2 → 2단계: AWS EC2·S3·CloudFront ([아키텍처](docs/02-design/architecture.md)) |

## 로컬 실행

JDK 25와 Docker가 필요합니다.

```bash
./gradlew bootRun   # MySQL(Docker Compose)을 자동으로 띄우고 실행
./gradlew test      # Testcontainers로 MySQL을 띄워 테스트
```

프론트는 Node 20.19 이상이 필요합니다. 개발 서버가 `/api` 요청을 `localhost:8080`으로 넘겨서, 백엔드를 먼저 띄운 뒤 실행합니다.

```bash
cd frontend
npm install
npm run dev     # http://localhost:5173 (백엔드가 다른 포트면 API_TARGET=http://localhost:8081 npm run dev)
npm run build   # 타입 검사 + 빌드 (dist/)
npm run lint
```

관리자 로그인을 쓰려면 아이디와 비밀번호의 BCrypt 해시를 환경 변수로 넣습니다. (비어 있으면 관리자 로그인이 막힘)

```bash
htpasswd -bnBC 10 "" '비밀번호' | tr -d ':\n'    # BCrypt 해시 만들기
ADMIN_USERNAME=admin ADMIN_PASSWORD_HASH='$2y$10$...' ./gradlew bootRun   # $가 있어 작은따옴표로
```

관리자 화면은 `npm run dev` 뒤 http://localhost:5173/admin 에서 로그인합니다.

## 주요 기능

**플레이**
- 선택지에 따라 갈라지는 1인칭 스토리 플레이 (로그인 없이 바로 시작, 끊긴 곳부터 이어보기)
- 선택 후 공개되는 "다른 사람들의 선택 비율"과 내가 지나온 경로
- 엔딩 도감 (본 엔딩 / 못 본 엔딩은 힌트만)
- 작품마다 다른 플레이 방식: 연애 시뮬레이션, 추리, 퀴즈(맞힌 개수로 엔딩), **방탈출 조사 장면**(그림 속 단서 찾기·확대, 자물쇠 풀기, 힌트)
- **대사 자동 넘김**: 직접 넘김 ↔ AUTO를 사용자가 고름. 글 길이에 맞춰 넘기고, 선택지·조사 장면에서는 멈춤
- **대사 음성**: 음성이 있는 작품은 소리를 켜면 줄마다 재생 (기본 꺼짐), 자동 넘김은 음성이 끝난 뒤 넘김
- 홈: 관리자가 고른 **대표 작품**이 맨 위 큰 카드, 작품 제목 옆 **NEW**(첫 공개 7일)·**HOT**(최근 7일 플레이한 사람 수 상위 2개), 보다 만 작품이 있으면 맨 위 **이어보기** 카드
- **회차가 다음 화로 이어짐**: 앞 화에서 어떤 결말을 봤는지에 따라 다음 화 시작 장면이 달라짐 (서버가 내 기록으로 정함). 1~2화 무료, 3화부터는 출석으로 모은 포인트로 열기 (돈 결제는 2차 범위)
- 보관함(최근 플레이·나중에 볼 작품), 카카오·구글 로그인(필요할 때만, 기기 기록을 계정으로 합침), 내 기록 지우기·탈퇴
- **포인트·출석 체크** (회원): 연속 출석 7·14·21·28일째에 100·120·140·160P, 28일 주기로 다시 시작하고 하루라도 빠지면 1일부터. 포인트는 적립·사용·소멸을 한 줄씩 남기는 원장으로 관리하고, 같은 일로 두 번 적립되지 않게 DB 유니크 키로, 동시에 와도 잔액이 틀리지 않게 잔액 행 잠금으로 막음 (동시 요청 테스트로 확인). 보상 날에는 축하 창(+100P), 아닌 날에는 "3일만 더 출석하면 100P" 알림
- **접근성·화면 설정**: 글씨 크기 작게·보통·크게 (글씨를 모두 rem으로 써서 휴대폰 글씨 크기 설정도 따라감), 글자색 대비 WCAG AA 4.5:1 이상, 키보드로 조작 가능, 이미지 대체 텍스트, 기기의 '동작 줄이기' 설정이면 화면 움직임을 끔

**관리자**
- 스토리 그래프 에디터 + 공개 전 그래프 검증 (도달 가능성, 순환 없음, 선택 횟수 동일, 미디어 존재, 조사 장면의 단서·자물쇠)
- 미리보기(기록을 남기지 않는 플레이), 장면 그림·영상·대사 음성 업로드
- 작품 비공개·다시 공개, 홈 대표 지정
- 관리자 계정·기능별 권한, 바꾼 내용은 모두 수정 이력으로 남김

**운영**
- 릴스별 유입 경로(UTM)와 방문 이벤트 기록, 선택 비율·엔딩 분포는 1분마다 집계 (KPI 화면은 운영 데이터가 쌓인 뒤)
- 버전 태그를 붙이면 GitHub Actions가 서버를 교체 (Docker, nginx, Cloudflare)

## 성과 요약

> 운영 후 채웁니다. 예: "선택지 2번 이탈률 ○% → ○%, 1화 완주율 ○% → ○%"

## 콘텐츠 안내

작품 속 이미지는 AI 이미지 생성 도구(Google Gemini)로, 일부 작품의 대사 음성은 AI 음성 합성(Google Gemini)으로 만들었습니다. 등장인물·배경·이야기는 모두 창작이며, 실제 인물·사건과 관계없고 다른 작품의 캐릭터나 그림체를 따라 만들지 않습니다. 서비스의 AI 이미지·음성 안내 화면(`/ai-notice`)에도 같은 내용을 적었습니다.
