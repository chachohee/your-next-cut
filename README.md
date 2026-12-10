# 다음 컷은 네가 (your-next-cut)

> 골라서 진행하는 1인칭 선택형 애니. 인스타그램 릴스로 선택지 직전까지 보고, 웹에서 직접 골라 이야기를 진행하는 서비스.
> 모든 선택은 데이터로 쌓이고, 그 데이터로 스토리와 서비스를 개선합니다.

**🔗 서비스** [yournextcut.com](https://yournextcut.com) · **📸 인스타그램** [링크 예정] · **📄 기획·기술 선택 근거(Notion)** [링크 예정]

## 화면

| 홈 | 작품 상세 | 플레이 | 선택 |
|---|---|---|---|
| <img src="docs/assets/screens/1-home.webp" width="200" alt="홈: 장르 칩, 대표 작품 카드, 출시 예정 장르"> | <img src="docs/assets/screens/2-detail.webp" width="200" alt="작품 상세: 로그라인, 선택·엔딩 수, 엔딩 슬롯, 시작 버튼"> | <img src="docs/assets/screens/3-play.webp" width="200" alt="플레이: 장면 그림과 하단 대사 카드"> | <img src="docs/assets/screens/4-choice.webp" width="200" alt="선택: 마지막 대사, 어떻게 할까?, A·B 선택지"> |

| 선택 결과 | 엔딩 | 엔딩 도감 |
|---|---|---|
| <img src="docs/assets/screens/5-result.webp" width="200" alt="선택 결과: 다른 사람들의 선택 비율, 지나온 경로"> | <img src="docs/assets/screens/6-ending.webp" width="200" alt="엔딩: 엔딩 컷, 마지막 대사, 이 엔딩을 본 비율"> | <img src="docs/assets/screens/7-endings.webp" width="200" alt="엔딩 도감: 본 엔딩은 그림, 못 본 엔딩은 힌트만"> |

로컬 연습 환경(버리는 DB)에 실제 작품 두 편을 올리고 찍은 화면입니다. 비율·플레이 수는 테스트로 몇 번 플레이한 값이라 운영 수치가 아닙니다.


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

- 선택지에 따라 갈라지는 1인칭 스토리 플레이 (로그인 없이 바로 시작)
- 선택 후 공개되는 "다른 사람들의 선택 비율"
- 엔딩 도감 (본 엔딩 / 못 본 엔딩)
- 관리자 스토리 에디터 + 저장 시 스토리 그래프 검증
- 릴스별 유입 추적(UTM)과 KPI 집계

## 성과 요약

> 운영 후 채웁니다. 예: "선택지 2번 이탈률 ○% → ○%, 1화 완주율 ○% → ○%"

## 콘텐츠 안내

작품 속 이미지는 AI 이미지 생성 도구(Google Gemini)로 만들었습니다. 등장인물·배경·이야기는 모두 창작이며, 다른 작품의 캐릭터나 그림체를 따라 만들지 않습니다. 서비스의 AI 이미지 안내 화면(`/ai-notice`)에도 같은 내용을 적었습니다.
