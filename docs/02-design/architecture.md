# 아키텍처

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

## 도메인 하나로 묶기 (Notion T-13)
CloudFront 하나가 경로로 나눠 보냄: `/api/*` → EC2, 나머지 → S3.
- 프론트와 API가 같은 도메인 → CORS 설정 없음, 관리자 세션 쿠키 `SameSite=Strict` 그대로 동작
- HTTPS는 CloudFront의 무료 인증서(ACM)로 처리 → EC2 앞에 로드밸런서(ALB)를 두지 않음
- `/api/*` 동작: 캐시 끔, 헤더(`X-Visitor-Id`, `X-CSRF-TOKEN`)·쿠키·쿼리를 EC2까지 전달
- EC2 보안 그룹은 CloudFront에서 오는 요청만 허용 (CloudFront를 거치지 않는 직접 접속 차단)
- 비용: `/api/*` 경로 추가에 따로 붙는 요금 없음, API 요청도 CloudFront 요청 수에 포함. 요금제는 배포할 때 공식 가격표로 확인 [ ]

## 로컬
Vite 개발 서버가 CloudFront 역할: `/api` 요청을 `localhost:8080`으로 프록시 → 운영과 같은 "도메인 하나" 구조
