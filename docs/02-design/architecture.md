# 아키텍처

작고 싸게 먼저 배포하고, 트래픽이 커지면 AWS의 관리형 구성으로 옮깁니다 (Notion T-15·T-19·T-20).
**코드는 두 단계에서 같고, 설정값(주소·키)과 데이터만 바뀌도록** 만듭니다.

## 1단계: 서버 한 대 (지금)
AWS Lightsail 서울 2GB 서버 한 대(월 $12)에 Docker Compose로 띄웁니다. DB는 그 서버 안의 MySQL입니다. 서버 설정·배포 순서는 [deploy.md](../03-implementation/deploy.md)
- 처음 계획은 Oracle Cloud 무료 서버였지만 오사카 리전에 4일 동안 자리가 나지 않아 옮김 (2026-12-10, T-19). 신규 크레딧 대상이 아니어서 같은 2GB EC2(월 약 $21)보다 정액인 Lightsail을 고름 (T-20)

```mermaid
flowchart LR
    IG[Instagram 릴스] -->|프로필 링크 + UTM| FE[React PWA / 관리자 에디터]
    FE -->|모든 요청, 도메인 하나| CF[Cloudflare HTTPS]
    CF --> NG[nginx]
    subgraph VM[AWS Lightsail 서울 2GB 서버 1대, Docker Compose]
        NG -->|/api/*| API[Spring Boot]
        NG -->|화면 파일| STATIC[(빌드된 프론트)]
        API --> DB[(MySQL)]
    end
    FE -->|이미지·영상 읽기, Presigned URL 업로드| R2[(Cloudflare R2)]
    API -->|수정 이력 1년마다 이관| R2
    GH[GitHub Actions] -->|Docker 이미지 배포| VM
```

| 역할 | 1단계 (서버 한 대) | 2단계 (AWS 관리형) | 옮길 때 바꾸는 것 |
|---|---|---|---|
| API 서버 | Lightsail 서버(x86), Docker | EC2, 같은 Docker 이미지 | 배포 대상 주소 |
| DB | 같은 서버의 MySQL 컨테이너 (외부 포트 없음) | 같은 방식 또는 RDS [ ] | `mysqldump` → 복원 |
| 화면 파일 | 같은 서버의 nginx | S3 + CloudFront | 빌드 결과 올리는 곳 |
| 이미지·영상·이력 보관 | Cloudflare R2 (S3와 같은 API) | S3 | 엔드포인트·키 환경 변수, 파일 복사 |
| HTTPS | `yournextcut.com`(Cloudflare에서 구입): Cloudflare(사용자 쪽) + 원본 인증서(Cloudflare → nginx, Full strict) | CloudFront + ACM | DNS |

- **도메인 하나 구조는 그대로** (Notion T-13): nginx가 `/api/*`는 Spring으로, 나머지는 프론트 빌드 파일로 보냄 → CORS 없음, 관리자 세션 쿠키는 `SameSite=Lax`(카카오·구글 로그인에서 돌아올 때 쿠키가 붙어야 해서 Strict에서 바꿈, T-16. 관리자 API는 CSRF 토큰으로 따로 확인)
- **S3 코드는 AWS SDK로 한 번만**: R2가 S3 API를 따르므로 Presigned URL 발급·이력 업로드 코드는 엔드포인트만 설정으로 받음
- **실제 IP**: Spring은 같은 Docker 네트워크의 nginx가 보낸 `X-Forwarded-For`만 믿음. nginx는 받은 헤더에 덧붙이지 않고 접속한 주소로 **덮어씀** (브라우저가 보낸 값으로 위조 방지)
  - Cloudflare를 거치면 nginx가 보는 접속 주소는 Cloudflare 서버 → **Cloudflare IP 범위에서 온 요청만** `CF-Connecting-IP`를 실제 IP로 씀 (`deploy/nginx/cloudflare-real-ip.conf`). 다른 곳에서 보낸 `CF-Connecting-IP`·`X-Forwarded-For`는 무시 (로컬에서 확인)
- **보안 헤더**는 nginx가 붙임: CSP(스크립트·스타일은 우리 파일만, 이미지·영상은 R2 공개 주소, 업로드는 R2 저장소 주소만), HSTS, `nosniff`
- **배포**: main에 머지하면 GitHub Actions가 서버 CPU(x86)용 이미지를 만들어 SSH로 보내고 교체 (이미지 저장소 없이)
- **서버 방화벽**: 443은 Cloudflare IP 범위만, 80 닫음, 22는 키 로그인만 (Lightsail 방화벽)
- **백업**: 매일 `mysqldump` → 서버 7일치 + R2 `backups/` 30일
- DB 포트는 밖으로 열지 않음 (같은 Docker 네트워크의 Spring만 접속)

### 도메인: `yournextcut.com` (2026-12-06 구입, Notion T-15)
| 주소 | 가리키는 곳 |
|---|---|
| `yournextcut.com` | 서버(nginx): 화면 + `/api` |
| `media.yournextcut.com` | R2 버킷 (이미지·영상 읽기) |

- Cloudflare Registrar에서 구입: 도매가 그대로(.com 1년 $11.17), 연장도 같은 가격, 자동 연장. DNS·HTTPS·캐시도 같은 계정에서 (2단계의 CloudFront 역할)
- 사지 않으면: R2 기본 주소(`r2.dev`)는 Cloudflare가 "개발용, 요청 수 제한"이라고 안내 → 미디어를 서버 디스크에 두고 업로드 방식도 바꿔야 해서, 이미 만든 R2 코드를 그대로 쓰려고 구입

### PWA (홈 화면 앱)
- `manifest.webmanifest` + 아이콘(192·512, 안드로이드 원형으로 잘려도 보이게 가운데 80% 안에 그림) + iOS용 `apple-touch-icon`
- 서비스 워커 `frontend/public/sw.js`: 라이브러리(Workbox) 없이 규칙 3개만
  | 요청 | 방식 | 이유 |
  |---|---|---|
  | 화면 주소(이동) | 네트워크 먼저, 실패하면 저장본 `index.html` | 배포하면 바로 새 화면, 끊겨도 빈 화면 대신 앱 화면(“불러오지 못했어요 · 다시 시도”) |
  | `/assets/*` | 저장본 먼저 | 파일 이름에 내용 해시 → 이름이 같으면 내용도 같음 |
  | `/api/*`, 다른 주소(R2 이미지) | 건드리지 않음 | 선택 비율·기록은 항상 최신이어야 함. 이미지는 브라우저 기본 캐시 |
- 배포마다 워커가 바뀌게 빌드 때 `index.html` 해시를 워커 안에 넣음(`vite.config.ts`) → 새 워커가 지난 저장본을 지움. nginx는 `sw.js`·`manifest`를 캐시하지 않게 내보냄
- 오프라인 플레이는 하지 않음 (선택마다 서버 기록이 필요)

## 2단계: AWS (옮길 조건이 되면)

```mermaid
flowchart LR
    IG[Instagram 릴스] -->|프로필 링크 + UTM| FE[React PWA / 관리자 에디터]
    FE -->|모든 요청, 도메인 하나| CDN[CloudFront]
    CDN -->|/api/* 캐시 없음| API[Spring Boot / EC2]
    CDN -->|화면 파일, 이미지·영상| S3[(S3)]
    API --> DB[(MySQL)]
    FE -->|Presigned URL 업로드| S3
    GH[GitHub Actions] -->|Docker 이미지 배포| API
```
- CloudFront 하나가 경로로 나눠 보냄: `/api/*` → EC2(캐시 끔, 헤더·쿠키·쿼리 전달), 나머지 → S3 (T-13)
- HTTPS는 CloudFront의 무료 인증서(ACM) → EC2 앞에 로드밸런서(ALB)를 두지 않음
- EC2 보안 그룹은 CloudFront에서 오는 요청만 허용
- 비용은 옮길 때 공식 가격표로 확인 [ ]

### 옮길 조건 (Notion T-15)
- 메모리 2GB로 모자라 4GB 요금제로도 부족할 때
- 트래픽이 서버 1대로 감당되지 않을 때 (응답 시간·CPU를 운영 리포트로 확인)
- 그림 전송량이 커져 Cloudflare 무료 범위를 넘을 때

## 로컬
Vite 개발 서버가 nginx(1단계)·CloudFront(2단계) 역할: `/api` 요청을 `localhost:8080`으로 프록시 → 운영과 같은 "도메인 하나" 구조
