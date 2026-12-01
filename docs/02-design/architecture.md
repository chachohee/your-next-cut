# 아키텍처

```mermaid
flowchart LR
    IG[Instagram 릴스] -->|프로필 링크 + UTM| FE[React PWA]
    FE -->|REST| API[Spring Boot / EC2]
    API --> DB[(MySQL)]
    FE -->|이미지·영상| CDN[CloudFront]
    CDN --> S3[(S3)]
    ADMIN[관리자 에디터] -->|Presigned URL 업로드| S3
    GH[GitHub Actions] -->|Docker 이미지 배포| API
```
