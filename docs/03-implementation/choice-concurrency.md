# 같은 세션에 선택이 동시에 들어올 때 (낙관적 락과 데드락)

> 관련: [ERD](../02-design/erd.md) 플레이 메모, [API 명세](../02-design/api.md) 3.9, `PlayService.choose`, `PlayConcurrencyTest`

## 문제
선택 버튼을 빠르게 두 번 누르거나 두 탭에서 동시에 고르면, 같은 세션에 선택 요청이 동시에 두 개 들어옵니다. 두 요청이 모두 "현재 장면의 선택지인가?" 확인을 통과하면 한 장면에서 두 번 고른 기록이 남고 선택 비율이 틀어집니다.

## 설계
- `play_session.version` + JPA `@Version`(낙관적 락). 두 번째 요청의 `UPDATE … WHERE version = 0`이 0행이 되어 실패
- 흔한 작성 방식은 세션 이동 → `choice_log` 저장 → 이벤트 저장 → 커밋 때 한꺼번에 flush. 이 방식이면 FK 락 때문에 데드락이 날 것으로 예상해서, 세션 UPDATE를 먼저 보내도록 구현했습니다.

## 테스트로 확인
스레드 두 개가 `CyclicBarrier`로 동시에 같은 세션에 선택을 보내는 것을 20번 반복했습니다. (`PlayConcurrencyTest`, Testcontainers MySQL 8.4) 예상이 맞는지 보려고 순서를 일부러 흔한 방식으로 바꿔서도 돌렸습니다.

| 순서 | 결과 (20회) |
|---|---|
| INSERT(`choice_log`, 이벤트) 다음에 세션 UPDATE | **20번 모두 데드락** (`Deadlock found when trying to get lock`) |
| 세션 UPDATE를 먼저 flush한 뒤 INSERT | 20번 모두 한 번만 성공, 나머지는 409 `CONCURRENT_CHOICE`, 데드락 0 |

## 원인
1. Hibernate는 flush할 때 **INSERT를 UPDATE보다 먼저** 보냅니다. 코드에서 세션을 먼저 바꿔도 SQL은 `choice_log` INSERT가 먼저 나갑니다.
2. InnoDB는 자식 행을 INSERT할 때 FK가 가리키는 부모 행(`play_session`)에 **공유 락(S)**을 겁니다.
3. 두 트랜잭션이 모두 같은 세션 행에 공유 락을 잡은 상태에서, 각자 그 행을 UPDATE하려고 **배타 락(X)**을 기다립니다 → 서로를 기다리는 데드락.
4. MySQL이 한쪽을 강제로 롤백하므로 기록이 두 번 남지는 않지만, 응답이 409가 아니라 500(데드락 예외)이 되고 매번 데드락 비용이 듭니다.

## 해결
세션을 바꾼 직후 **`playSessionRepository.flush()`로 세션 UPDATE만 먼저 DB에 보냅니다.**
- 첫 요청이 세션 행의 배타 락을 먼저 잡고, 두 번째 요청은 UPDATE에서 기다립니다.
- 첫 요청이 커밋되면 두 번째 요청의 `UPDATE … WHERE version = 0`은 0행 → `ObjectOptimisticLockingFailureException`
- 이 예외를 커밋 시점(컨트롤러 밖)이 아니라 flush하는 자리에서 잡아 `BusinessException(CONCURRENT_CHOICE)`, 409로 응답합니다.

## 배운 것
- 낙관적 락만으로 끝나지 않는다. **SQL이 실제로 나가는 순서**와 **FK가 잡는 락**까지 봐야 한다.
- 비관적 락(`SELECT … FOR UPDATE`)으로 처음부터 줄을 세우는 방법도 있지만, 충돌이 드문 상황(같은 사람의 더블 클릭)에 매번 락을 잡을 이유가 없어서 낙관적 락 + UPDATE 먼저를 유지했다.
