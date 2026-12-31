# 배포 (1단계: AWS Lightsail 서버 + Cloudflare)

구성은 [architecture.md](../02-design/architecture.md) 1단계, 결정은 Notion T-15·T-19·T-20.
**서버는 AWS Lightsail 서울(2GB) 한 대이고, DB는 그 서버 안의 MySQL 그대로**입니다.
처음에는 Oracle Cloud 무료 서버로 정했지만 오사카 리전에 4일 동안 자리가 나지 않아(378번 시도) 2026-12-10에 옮겼습니다.

## 파일
| 파일 | 하는 일 |
|---|---|
| `Dockerfile` | API 이미지 (Spring Boot jar + JRE) |
| `deploy/nginx/Dockerfile` | 화면 이미지 (프론트 빌드 결과 + nginx 설정) |
| `deploy/nginx/templates/default.conf.template` | `/api/*`는 Spring으로, 나머지는 화면 파일. 보안 헤더(CSP 등), 캐시, IP별 요청 횟수 제한(security.md 15번) |
| `deploy/nginx/preload-conf.mjs` | 이미지를 빌드할 때 `index.html`에서 js·css 이름을 읽어 `Link` 헤더 설정을 만듦. Cloudflare Early Hints(Speed → Settings에서 켬)가 이 헤더로 js·css·그림 서버를 HTML보다 먼저 알림 |
| `deploy/nginx/cloudflare-real-ip.conf` | Cloudflare에서 온 요청만 실제 사용자 IP(`CF-Connecting-IP`)를 믿음 |
| `deploy/compose.yaml` | 서버에서 띄우는 구성: MySQL + API + nginx. DB 포트는 밖으로 열지 않음 |
| `deploy/.env.example` | 서버의 `.env` 예시 (실제 값은 서버에만) |
| `deploy/backup.sh` | DB 백업 (서버 7일치 + R2 `backups/`) |
| `.github/workflows/deploy.yml` | 버전 태그(`v1.0.0`)를 올리면 이미지를 만들어 서버에 보내고 교체 |

### 배포 흐름
1. dev → main 머지 → **버전 태그를 올림**(아래 "버전 올리기") → GitHub Actions가 서버 CPU(x86, `linux/amd64`)용 이미지 2개를 만듦. 이미지 이름도 그 버전(`your-next-cut-api:v1.0.0`)
2. 이미지를 파일로 묶어 SSH로 서버에 보냄 (이미지 저장소를 쓰지 않음: 비공개 저장소 용량·토큰이 필요 없음)
3. 서버에서 `deploy/deploy.sh` 실행: `docker compose up -d` → Spring이 뜰 때 Flyway 마이그레이션 → API 응답을 확인하면 끝. 안 뜨면 이전 버전으로 되돌리고 실패로 표시 (아래 "배포 실패 때 자동 되돌리기")
4. 되돌리기용으로 최근 3개 버전의 이미지만 서버에 남김

- 교체하는 동안 접속이 끊김: 운영 정상 배포에서 약 20초 (2026-12-27 v1.15.1, 1초마다 API를 불러 잼) (서버 1대라 무중단 배포는 하지 않음)
- 저장소 변수 `DEPLOY_ENABLED=true`를 넣기 전에는 배포가 돌지 않음
- main에 머지만 해서는 배포하지 않음. 같은 버전을 다시 배포하려면 Actions → deploy → Run workflow에서 그 태그를 고름
- dev → main PR을 머지해도 dev 브랜치는 지워지지 않음 (dev는 보호 브랜치라 "머지 후 브랜치 자동 삭제"가 건너뜀, [branch-strategy.md](branch-strategy.md))

### 배포 실패 때 자동 되돌리기
`deploy/deploy.sh` (2026-12-27). 새 파일은 서버의 `incoming/`에 먼저 올려서, 교체 전까지 떠 있는 버전의 `compose.yaml`을 건드리지 않음

1. 새 이미지를 넣고 지금 `compose.yaml`을 `compose.prev.yaml`로 남김
2. 새 버전으로 교체하고 nginx 컨테이너 안에서 API를 불러 봄 (최대 3분, API가 2번 죽었다 켜지면 바로 실패)
3. 뜨면 `current-tag`에 적고 옛 이미지를 정리
4. 안 뜨면 API 로그를 남기고 `current-tag`의 버전과 이전 `compose.yaml`로 되돌린 뒤 다시 확인. **되돌렸어도 Actions는 실패로 끝남**

못 막는 것
- 서버는 뜨는데 기능이 틀린 버그: 확인을 통과하므로 아래 "되돌리기"로 직접
- DB: 되돌아가지 않음. 칸·테이블을 지우거나 이름을 바꾼 배포는 백업에서 복원
- 마이그레이션이 중간에 실패: 이전 버전은 뜨지만, **고친 버전도 정리하기 전에는 뜨지 않음** (`Detected failed migration`). MySQL은 테이블 변경을 취소하지 못해 앞부분만 반영된 채 남음 → 백업한 뒤 반만 만들어진 테이블·칸을 지우고, `flyway_schema_history`에서 그 버전의 `success = 0` 줄을 지운 다음 다시 배포

### 버전 올리기
`vMAJOR.MINOR.PATCH` (예: `v1.0.0`). main에 머지한 뒤:
```
gh release create v1.0.1 --target main --generate-notes
```
태그와 GitHub 릴리스(그 사이 PR 목록)가 같이 생기고, 태그가 올라가면 배포가 시작됨. 버전마다 `release/X.Y` 브랜치를 남기고 패치는 거기서 냄 ([branch-strategy.md](branch-strategy.md))
- PR 제목에 `@Immutable` 같은 어노테이션은 백틱으로 감쌈. 릴리스 노트에 그대로 들어가 GitHub 사용자 멘션이 됨
- **PATCH** (`v1.0.1`): 버그 수정, 문구·스타일
- **MINOR** (`v1.1.0`): 새 기능, 하위 호환되는 DB 마이그레이션
- **MAJOR** (`v2.0.0`): 데이터·URL 구조가 크게 바뀌어 이전 버전으로 되돌릴 수 없을 때

## 처음 한 번 (계정이 필요해서 직접)

### 1. 도메인과 Cloudflare
- ✅ `yournextcut.com` 구입 (Cloudflare Registrar, 자동 연장)
- DNS에 서버 IP로 `yournextcut.com` `A` 레코드, **프록시 켬**(주황 구름)
- SSL/TLS 모드 **Full (strict)**, "Always Use HTTPS" 켬
- SSL/TLS → Origin Server → 원본 인증서 만들기 → 서버의 `~/your-next-cut/certs/origin.pem`, `origin.key`로 저장 (`chmod 600 origin.key`). Cloudflare ↔ 서버 구간도 HTTPS

### 2. R2
- 버킷 만들기 → 공개 접근: **사용자 도메인 연결** `media.yournextcut.com` → `.env`의 `MEDIA_BASE_URL`, `MEDIA_ORIGIN`
- **CORS**: 관리자 화면에서 바로 올릴 수 있게 `AllowedOrigins: https://yournextcut.com`, `AllowedMethods: PUT`, `AllowedHeaders: content-type`
- **수명 주기 규칙**: `audit-logs/` 5년 뒤 삭제(api.md 4.0-4), `backups/` 30일 뒤 삭제
- API 토큰: **이 버킷만, 객체 읽기·쓰기** → `.env`의 `STORAGE_ACCESS_KEY_ID`, `STORAGE_SECRET_ACCESS_KEY`

### 3. AWS Lightsail 서버 ✅ (2026-12-10)
- **계정**: AWS 유료 플랜(예전 계정 때문에 신규 크레딧 대상 아님 → 첫날부터 과금). 루트 MFA, 예산 알림 월 $15(85%·100%·예상 100%). 휴대폰 콘솔 앱은 보기 전용 IAM 사용자, CLI는 Lightsail만 다루는 IAM 사용자
- **인스턴스** `yournextcut`: 서울 `ap-northeast-2a`, Ubuntu 24.04, $12 요금제(2GB 메모리, 2 vCPU, 60GB SSD, 3TB 전송, **x86**), 듀얼 스택. 자동 스냅샷 끔(백업은 `backup.sh`)
- **고정 IP** `yournextcut-ip`를 붙임 (서버에 붙어 있는 동안 무료). SSH 키는 `~/.ssh/yournextcut_server`
- **방화벽(Lightsail)**: **443은 Cloudflare IP 범위만**(IPv4·IPv6, [cloudflare.com/ips](https://www.cloudflare.com/ips/)), **80 닫음**(기본값은 열림), 22는 열어 둠(GitHub Actions 실행기 IP가 많고 바뀜). SSH는 키 로그인만(비밀번호·root 비밀번호 로그인 꺼짐 확인)
  ```
  aws lightsail put-instance-public-ports --instance-name yournextcut --port-infos file://ports.json
  ```
  `ports.json`은 22(전체)와 443(`cidrs`·`ipv6Cidrs`에 Cloudflare 범위). 이 명령은 목록 전체를 **바꿔치기**하므로 22도 같이 넣음. Cloudflare 범위가 바뀌면 다시 실행 [ ] 바뀐 걸 알아채는 방법
- **서버 준비 스크립트** (내 컴퓨터에서 한 줄): `ssh -i ~/.ssh/yournextcut_server ubuntu@(IP) 'bash -s' < deploy/setup-server.sh`
  - Docker 설치(공식 apt 저장소), 접속 사용자를 `docker` 그룹에 추가
  - **스왑 2GB** (`vm.swappiness=10`: 메모리가 거의 찼을 때만 씀)
  - 서버 안 방화벽(iptables)에 막는 규칙이 있을 때만 그 앞에 443 허용 (Lightsail Ubuntu는 비어 있어 할 일 없음, Oracle 이미지는 REJECT가 있었음)
  - 시간대 Asia/Seoul (백업 cron 시각), `~/your-next-cut/{certs,backups}` 폴더, nginx 로그 logrotate
  - 여러 번 돌려도 같은 결과 (실제 서버에서 두 번 돌려 확인)
- `.env` 복사: `scp -i ~/.ssh/yournextcut_server ~/yournextcut-server.env ubuntu@(IP):your-next-cut/.env` → 서버에서 `chmod 600 ~/your-next-cut/.env` (예시는 `deploy/.env.example`)
  - `ADMIN_PASSWORD_HASH`처럼 `$`가 들어간 값은 **작은따옴표**로 감쌈. 안 감싸면 compose가 `$2a` 등을 변수로 읽어 값이 깨짐
- 로그: 모든 컨테이너 로그 10MB × 3개까지 (넘으면 오래된 것부터 지움). nginx 접속·오류 로그는 방문자 IP가 남아 파일(`logs/nginx/`)로 빼고 logrotate로 90일 뒤 지움 (개인정보처리방침 2번 "3개월")
- 메모리(2GB 서버): API 컨테이너 상한 1GB(힙 최대 768MB, `API_MEMORY_LIMIT`), MySQL 버퍼 풀 256MB(`MYSQL_BUFFER_POOL`), 넘치면 스왑. 리허설에서 데이터가 거의 없을 때 api 513MB·mysql 495MB. 모자라면 $24(4GB) 요금제로 올리고 두 값을 늘림

### 3-1. 카카오·구글 로그인 (첫 배포 후)
- 키 5개(`KAKAO_CLIENT_ID`·`SECRET`·`ADMIN_KEY`, `GOOGLE_CLIENT_ID`·`SECRET`)는 `.env`에 (2026-12-09 앱 등록, 운영 주소 `https://yournextcut.com/api/auth/oauth2/callback/{kakao,google}` 등록됨)
- 카카오 콘솔 [앱] > [웹훅] > [연결 해제 웹훅]: `https://yournextcut.com/api/auth/kakao/unlink` 등록·사용함 ([api.md](../02-design/api.md) 3.18). `KAKAO_ADMIN_KEY`가 **대표 어드민 키**인지 확인(웹훅이 이 키로 옴). Cloudflare를 거쳐 들어오므로 서버 방화벽은 그대로
- 구글 콘솔 [대상]: 테스트 → **프로덕션으로 게시**. [브랜딩]에 홈페이지·처리방침·약관 링크

### 4. GitHub Actions
- 배포용 SSH 키를 따로 만듦: `ssh-keygen -t ed25519 -f deploy_key -N ""` → 공개 키는 서버 `~/.ssh/authorized_keys`에, 비밀 키는 Secret으로 (내 컴퓨터에서 지움)
- **Secrets**: `DEPLOY_HOST`(서버 고정 IP), `DEPLOY_USER`(`ubuntu`), `DEPLOY_SSH_KEY`, `DEPLOY_KNOWN_HOSTS`(이미 접속해 본 내 컴퓨터의 `ssh-keygen -F (서버 IP)` 결과 줄. 가짜 서버로 배포되지 않게 지문을 고정. `ssh-keyscan` 결과와 같은지 확인) ✅ 2026-12-10
- **Variables**: `DEPLOY_PLATFORM=linux/amd64` ✅ (기본값도 amd64. ARM 서버면 `linux/arm64`), `DEPLOY_ENABLED=true`(원본 인증서를 서버에 넣은 뒤)

### 5. 백업 예약 (서버에서 `crontab -e`) ✅ 2026-12-10
```
30 4 * * * $HOME/your-next-cut/backup.sh >> $HOME/your-next-cut/backup.log 2>&1
```
- R2 토큰은 올리기만 됨(목록 조회는 AccessDenied). 올라갔는지는 Cloudflare R2 화면의 `backups/`에서 확인
- 기록 지우기: 매일 새벽 5시 API가 스스로 1년 쓰지 않은 방문자 기록을 지움 (cron 설정 없음, 백업 뒤라 지운 기록도 백업에는 최대 30일 남음 — 처리방침 2번)

### 6. 첫 배포 후 확인 ⏳
- [x] 사이트·관리자 로그인이 열림 (2026-12-10), 수정 이력의 IP가 내 IP (Cloudflare IP가 아님)
- [x] 관리자 화면에서 파일 올리기 → R2에 올라가고 화면에 보임 (2026-12-10, 두 작품 그림 22장)
- [ ] 서명과 다른 형식·크기로 올리면 R2가 거절 (security.md 12번)
- [x] `backup.sh`를 한 번 돌려 R2 `backups/`에 파일이 생김 (2026-12-10 서버에서 성공, R2 화면 확인은 [ ]), 수명 주기 규칙이 보임
- [ ] 서버 IP로 직접 접속하면 막힘 (Cloudflare를 거쳐야만)
- [ ] `~/your-next-cut/logs/nginx/access.log`에 접속이 남고 `/etc/logrotate.d/your-next-cut`가 있음 (90일 보관)
- [ ] 카카오 연결 해제 웹훅: 카카오로 가입 → 카카오계정 "연결된 서비스 관리"에서 끊기 → 서버 로그에 `카카오 연결 해제 웹훅: 회원 탈퇴 처리`, 내 계정이 비회원으로 보임
- [x] Cloudflare 이메일 라우팅: `contact@yournextcut.com` → 개인 메일, 테스트 메일이 도착함 (2026-12-06)
- [ ] 처리방침·약관의 `[ 미정 ]` 없음: `frontend/src/pages/legal/operator.ts`에 운영자 성명·시행일, 처리방침에 R2 위치

## 운영
서버에서 compose 명령을 쓸 때는 먼저 `cd ~/your-next-cut && export IMAGE_TAG=$(cat current-tag)`

- **로그**: `docker compose logs -f api`
- **되돌리기**: 서버에 최근 3개 버전이 남아 있음. `docker images your-next-cut-api`로 확인 → `IMAGE_TAG=v1.0.0 docker compose up -d && echo v1.0.0 > current-tag`. 더 오래된 버전은 Actions → deploy → Run workflow에서 그 태그를 골라 다시 배포
  - DB 마이그레이션은 되돌아가지 않음. 마이그레이션은 컬럼·테이블을 더하기만 해서 이전 코드도 대부분 뜨지만, 지우거나 이름을 바꾼 버전이면 백업에서 복원
- **복원**: API를 멈추고(`docker compose stop api`) →
  `gunzip -c backups/(파일).sql.gz | docker compose exec -T mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" your_next_cut'` → `docker compose start api`
  - 서버가 사라졌으면 새 서버에서 R2의 `backups/` 파일을 받아 같은 방법으로 (덤프에 테이블 삭제·생성이 들어 있음)
- **환경 변수 넣기** (예: VAPID 키, `ADMIN_TWO_FACTOR_KEY`): 서버의 `~/your-next-cut/.env`를 고친 뒤 `docker compose up -d api` (`restart`는 새 값을 읽지 않음). API가 다시 뜨는 약 20초 동안 접속이 끊기고 관리자 로그인이 풀림
- **루트가 2단계 인증을 못 할 때** (휴대폰과 복구 코드를 모두 잃음): 서버에서
  `docker compose exec mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" your_next_cut -e "DELETE FROM admin_two_factor WHERE username = \"(루트 아이디)\""'` → 비밀번호만으로 로그인해 다시 켬. 다른 관리자는 루트가 관리자 계정 화면에서 초기화
- **서버를 잃었을 때**: 데이터는 R2 `backups/`로 되살림. 새 Lightsail 서버 → 이 문서 3·4번 → 복원

## 로컬에서 확인하는 법
서버와 같은 이미지·구성을 내 컴퓨터에서 띄움 (사용 중인 8080·5173과 겹치지 않게 `HTTPS_PORT`를 바꿈)
1. `docker build -t your-next-cut-api:check .`, `docker build -f deploy/nginx/Dockerfile -t your-next-cut-web:check .`
2. 빈 폴더에 `compose.yaml`, `backup.sh`, 테스트용 `.env`(`HTTPS_PORT=8443`), 자체 서명 인증서(`certs/`)
3. `IMAGE_TAG=check docker compose -p ync-deploy-check up -d` → `https://localhost:8443`
4. 끝나면 `docker compose -p ync-deploy-check down -v`
- 프로젝트 이름을 바꿔 띄웠으면 `backup.sh`도 같은 이름으로: `COMPOSE_PROJECT_NAME=ync-deploy-check bash backup.sh` (서버는 기본 이름 `your-next-cut`이라 필요 없음)
- 자체 서명 인증서라 브라우저가 서비스 워커 등록을 막음 (서버는 Cloudflare 원본 인증서라 됨)

### 되돌리기 연습 기록 (2026-12-27, Mac 로컬)
일부러 고장 낸 이미지를 `deploy.sh`로 배포하고 0.3초마다 API를 불러 멈춘 시간을 잼. 운영 정상 배포는 약 20초로 로컬의 두 배쯤이라(v1.15.1), 운영에서 되돌리면 아래보다 오래 걸릴 것으로 봄. 운영에서 되돌린 적은 아직 없음

| 상황 | 결과 | 멈춘 시간 |
|---|---|---|
| 정상 배포 | 새 버전 | 약 9~10초 |
| 켜지자마자 죽음 (Spring 설정 오류) | 이전 버전으로 되돌림 | 21초 |
| 새 설정값이 서버 `.env`에 없음 | 컨테이너를 바꾸기 전에 멈춤, `compose.yaml`도 이전 것으로 | 없음 |
| 떠 있지만 답이 없음 (기다리는 시간을 20초로 줄여서) | 이전 버전으로 되돌림 | 49초 (운영 설정 3분이면 3분 30초쯤으로 예상) |
| 새 테이블을 만든 뒤 죽음 | 테이블은 남고 이전 버전이 새 DB에서도 뜸 | 20초 |
| 마이그레이션이 중간에 실패 | 이전 버전으로 되돌림 | 16초 |
| 위 상태에서 고친 버전을 다시 배포 | 정리 전에는 실패하고 되돌림, 정리한 뒤에는 성공 | 15초 / 9초 |
| 되돌릴 버전도 고장 | "되돌리기도 실패" 로그를 남기고 실패로 끝남 | 계속 멈춤, 직접 확인 |

### 리허설 기록 (2026-12-07, dev `663908a`)
| 확인 | 결과 |
|---|---|
| 화면 7개(홈·상세·처리방침·약관·AI 안내·관리자 로그인·없는 주소) | 200 |
| 보안 헤더(CSP·HSTS·nosniff·Referrer·Permissions) | 모두 있음, 브라우저에서 CSP 차단 없음 |
| PWA: manifest `application/manifest+json`, sw.js·manifest `no-cache`, `__BUILD_ID__` 바뀜, assets 1년 캐시 | ✅ |
| 관리자 로그인 → 대본 두 편 입력 → 검증 → **공개** | ✅ |
| 사용자 4명 처음부터 엔딩까지(합류 자동 진행 포함), 엔딩 판정·도감 | ✅ |
| 선택 비율 1분 집계 (`choice_stat` 12건) | ✅ |
| nginx 로그 파일(`logs/nginx/`)에 남음, DB 포트 밖으로 안 열림 | ✅ |
| API 재시작 후 데이터 유지, 백업 → 지운 뒤 복원 | ✅ (선택 기록 0 → 12건 복원) |
| 메모리: api 513MB / mysql 495MB / nginx 18MB (데이터 거의 없을 때) | 6GB 서버로도 충분 |
| **고친 것**: nginx 로그만 UTC(+0000)로 찍혀 API·DB와 9시간 어긋남 → `TZ: Asia/Seoul` | ✅ |
