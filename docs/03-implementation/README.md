# 구현 노트

구현하면서 기록할 것:
- 주요 구현 포인트 (예: 스토리 그래프 검증, 선택 비율 집계 스케줄러)
- 트러블슈팅: 문제 → 원인 → 해결 → 결과

## 기록
- [같은 세션에 선택이 동시에 들어올 때 (낙관적 락과 데드락)](choice-concurrency.md)
- [선택 비율 집계: 서버가 두 대일 때 두 번 세지 않기](choice-stat-aggregation.md)
- [관리자 로그인 잠금: 동시에 몰아 보내면 5번 제한이 무너짐](admin-login-lockout.md)
- [공개와 편집이 겹칠 때: 검증한 그래프 ≠ 공개된 그래프](publish-lock.md)
- [배포: Oracle Cloud 무료 서버 + Cloudflare (설정·되돌리기·복원)](deploy.md)
- [부하 테스트: 로컬에서 운영과 같은 구성으로](load-test.md)
