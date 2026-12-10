# 쿼리 튜닝: 방문자 확인에 트랜잭션을 열지 않기 (2026-12-07)

> 관련: [추가만 하는 로그 튜닝](2026-12-event-log-immutable.md)(이 측정에서 발견), `VisitorRepository`, `CurrentVisitorArgumentResolver`, `VisitorCheckTransactionTest`

## 대상
방문자 헤더(`X-Visitor-Id`)가 필요한 모든 API의 방문자 확인. `@CurrentVisitor` 파라미터를 채우는 `CurrentVisitorArgumentResolver`가 `visitorRepository.existsById`를 부름

## 문제
- 로그 튜닝 측정의 원본 결과(`loadtest/results/event-log/`)에서 트랜잭션 수가 많은 원인을 따라가 보니, MySQL의 COMMIT 수가 "API 요청 수 + 방문자 확인 수"와 거의 같았음 → 방문자 확인마다 트랜잭션이 하나씩 따로 열리고 있었음
- 원인: `existsById`는 `SimpleJpaRepository`가 구현한 메서드라 클래스에 붙은 `@Transactional(readOnly = true)`를 따름. ArgumentResolver는 컨트롤러·서비스보다 먼저 돌아서, 서비스 트랜잭션과 별개로 하나가 더 생김
- 그 트랜잭션 하나가 SELECT 1개에 붙이는 문장: `SET autocommit=0`, `SET SESSION TRANSACTION READ ONLY`, `COMMIT`, `SET SESSION TRANSACTION READ WRITE`, `SET autocommit=1`
- 참고: 인터페이스에 직접 선언한 조회 메서드(`findByVisitorId` 같은 것)에는 Spring Data가 트랜잭션을 붙이지 않음. 그래서 `GET /api/me/account`의 COMMIT은 모두 방문자 확인에서 나온 것이었음

## 조치
`VisitorRepository`에 `existsById`를 다시 선언하고 `@Transactional(propagation = SUPPORTS)`
- SUPPORTS: 이미 트랜잭션 안에서 부르면 거기에 참여, 아니면 트랜잭션 없이(autocommit) SELECT만 보냄
- `existsById`를 부르는 곳은 방문자 확인 하나뿐 (다른 곳은 `save`, `getReferenceById`)
- 하는 일이 SELECT 하나라 트랜잭션이 없어도 결과가 같음. 확인 시점과 서비스 트랜잭션 사이에 방문자가 지워질 수 있는 틈은 바꾸기 전에도 같았고(트랜잭션이 따로였으므로), 그때는 FK 오류 → 401로 처리됨 (`GlobalExceptionHandler`)
- 고르지 않은 방법
  - ArgumentResolver에서 `JdbcTemplate`으로 직접 조회: 같은 효과지만 저장소를 거치지 않는 길이 하나 더 생김
  - `open-in-view`를 켜 요청 전체를 한 EntityManager로: 트랜잭션 수와는 상관없고, 화면 렌더링까지 DB 연결을 잡고 있게 됨 (지금은 꺼 둠)

## 결과
`VisitorCheckTransactionTest`: 커밋하는 통합 테스트(Testcontainers MySQL 8.4)에서 `GET /api/me/account` 한 번에 MySQL이 받은 문장 수를 서버 카운터(`SHOW GLOBAL STATUS`)의 차이로 셈. 실행할 때마다 같은 값이 나오는 개수이고, 응답 시간이 아님

| 요청 1번당 | 바꾸기 전 | 바꾼 뒤 |
|---|---|---|
| `COMMIT` (`Com_commit`) | 1 | **0** |
| `SET` (`Com_set_option`) | 4 | **0** |

- 방문자 헤더를 쓰는 요청(플레이 시작·선택·자동 진행·엔딩 도감·보관함·이벤트 기록 등)마다 위 문장 5개가 빠짐
- 응답 시간·초당 처리 수는 다시 재지 않음: 지난 측정에서 같은 조건의 두 번 실행 차이(초당 228 vs 194)가 이번 같은 크기의 변화보다 커서, 부하 테스트로는 효과를 가려낼 수 없다고 판단. 운영에서 MySQL `Com_commit`이 요청 수 수준으로 줄어드는지로 확인 [ ]
