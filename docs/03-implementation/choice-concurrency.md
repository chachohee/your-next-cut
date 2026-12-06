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

---

## 내 기록 지우기와 겹칠 때 (`DELETE /api/me`)

### 문제
지우기는 세션·선택 기록·이벤트·방문자를 지움. 같은 방문자의 선택·시작·방문 이벤트가 동시에 오면 두 트랜잭션이 같은 행(세션, 방문자)을 잠금

| 트랜잭션 | 잠그는 순서 |
|---|---|
| 선택 (`choose`) | 세션 행 배타 락(버전 UPDATE) → 방문자 행 공유 락(CHOICE 이벤트 INSERT의 FK 확인) |
| 시작 (`start`) | 세션 INSERT: 방문자 행 공유 락(FK 확인) → 세션 인덱스에 새 행 |
| 지우기 | **세션 행 → 방문자 행** (`SELECT ... FOR UPDATE`), 그다음 자식 → 부모 순서로 DELETE. 격리 수준 **READ COMMITTED** |

### 테스트로 확인 (`EraseConcurrencyTest`)
- 처음 쓴 테스트는 두 스레드를 같은 순간에 출발시키기만 했는데, **잠금 순서를 반대로 바꿔도 통과**했음 → 거의 항상 한쪽이 먼저 끝나 겹치는 순간이 안 생김. 이 테스트로는 순서가 맞는지 알 수 없음
- 그래서 겹치는 순간을 일부러 만든 테스트 2개를 추가 (한쪽이 잠금을 쥔 채 300ms 멈춘 사이 지우기가 들어옴)
  - 선택처럼: 세션 행을 쥔 채 → 이벤트 INSERT
  - 시작처럼: 방문자 행 공유 락을 쥔 채 → 세션 INSERT

| 지우기 구현 | 결과 |
|---|---|
| 세션 → 방문자 순서 + READ COMMITTED (지금) | 5개 테스트 통과(3번 반복), 남는 기록 0 |
| 방문자 먼저 잠금 | "선택처럼" 테스트에서 **MySQL 데드락** (`Deadlock found when trying to get lock`) |
| 기본 격리 수준(REPEATABLE READ) | "시작처럼" 테스트에서 **매번 데드락** |
| 잠금 없이 바로 DELETE | 시작 API와 동시 30회 중 5회 데드락 |

### READ COMMITTED가 필요한 이유 (한 번 틀렸던 판단)
- 기본 격리 수준에서 `SELECT ... WHERE visitor_id = ? FOR UPDATE`는 있는 행뿐 아니라 **이 방문자의 세션이 새로 들어갈 자리(갭)**까지 잠금
- 시작 API는 세션을 INSERT할 때 FK 확인으로 방문자 행 공유 락을 먼저 잡고, 그 갭에 행을 넣으려다 막힘. 지우기는 방문자 행을 기다림 → 서로 기다림
- 처음엔 이렇게 예상해서 READ COMMITTED를 넣었다가, 로컬에서 동시 실행 30회로 재현되지 않아 "확인 안 된 안전장치"라며 뺐음 → **CI(느린 환경)에서 바로 그 데드락이 남**
- 배운 것: 동시성 버그는 "재현 안 됨"이 "없음"이 아님. 타이밍에 기대지 말고 잠금을 쥔 채 멈추는 식으로 **겹치는 순간을 직접 만들어** 확인
- READ COMMITTED에서는 있는 행만 잠가 갭 락이 없음. 지우기는 잠근 뒤 DELETE 문을 다시 실행하므로(최신 커밋 기준으로 찾음), 그 사이 커밋된 세션도 같이 지워짐

### 지운 뒤 늦게 도착한 요청
- 지우기가 방문자 행을 잠근 뒤 들어온 시작·이벤트 요청은 FK 확인에서 기다렸다가, 방문자가 지워져 **FK 오류**로 끝남
- `GlobalExceptionHandler`가 방문자 FK(`fk_play_session_visitor`, `fk_event_log_visitor`) 위반만 **401 `VISITOR_NOT_FOUND`**로 바꿈 → 헤더 검사에서 걸렸을 때와 같은 응답이라 프론트는 새 방문자로 다시 시작. 다른 제약 위반은 그대로 500(내용 숨김)
- 선택 요청은 지우기가 세션을 먼저 잠가 버전 UPDATE가 0건 → 기존 409 `CONCURRENT_CHOICE`

