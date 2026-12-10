# 부하 테스트: 로컬에서 운영과 같은 구성으로

> 관련: `loadtest/` (compose.yaml, seed.py, history.sql, player.js, run.sh, top-queries.sql), [배포](deploy.md), [API 명세](../02-design/api.md)

## 목적
- 릴스 하나가 잘 퍼져 사람이 한꺼번에 들어오면 **어느 정도까지 버티는지, 어디서 먼저 느려지는지** 미리 알기
- 느려지는 곳이 나오면 원인(쿼리·커넥션·CPU)을 찾아 고치고, **고치기 전/후를 같은 조건으로** 비교하기

**이 문서의 수치는 내 Mac에서 잰 값이고, 운영 서버 수치가 아닙니다.** 운영 서버(Lightsail 2 vCPU, x86)는 CPU 종류와 속도가 달라서 절대값은 다를 수 있습니다. 같은 조건에서 고치기 전/후를 비교하는 데 씁니다.

## 구성 (`loadtest/compose.yaml`)
| | 운영 (deploy/compose.yaml) | 부하 테스트 |
|---|---|---|
| API | 같은 Dockerfile 이미지, 메모리 상한 2GB | 같음 |
| MySQL | 8.4, 버퍼 풀 512MB | 같음. 데이터는 메모리(tmpfs)에 두고 테스트 뒤 버림 |
| 서버 크기 | A1 1 OCPU(코어 1개) 또는 2 OCPU | `CPUSET=0`이면 API·MySQL이 **코어 1개를 나눠 씀**, `CPUSET=0-1`이면 2개 |
| nginx | 앞에서 HTTPS·정적 파일 | **뺌** (Cloudflare 인증서가 필요). API에 바로 보냄 |
| 그림·영상 | R2가 직접 줌 | 없음 (가짜 key). API 부하와 무관 |
| 부하 도구 | - | k6 (Mac에서 실행, 컨테이너가 쓰지 않는 코어) |

- 테스트한 컴퓨터: Apple M1(8코어), 메모리 8GB, Docker VM CPU 8개·메모리 4GB

## 데이터
- 작품 두 편: 대본(`docs/01-planning/stories/*-script.md`)을 관리자 API로 넣고 공개 (`seed.py`)
- **이미 쌓인 기록**: `--history N`으로 방문자·세션 N개, 끝난 세션마다 선택 기록 3개를 SQL로 넣음 (`history.sql`)
  - 이유: 엔딩 분포(`reachedPercent`)는 `play_session`을 바로 세서, 빈 DB에서는 빠르다가 기록이 쌓이면 느려질 수 있음
  - 기본 실행은 세션 10만 개. 운영 예상치가 아니라 "쌓인 뒤"를 보기 위한 테스트 값

## 시나리오 (`player.js`)
릴스를 보고 들어온 사람 한 명(가상 사용자 1명)이 프론트와 같은 순서로 API를 부르고, 화면을 읽는 시간만큼 쉽니다.

1. 홈: 방문자 발급 → 방문 이벤트 → 장르·작품 목록 (3초)
2. 작품 상세: 상세(내 엔딩 수) → 이어보기 확인 (4초)
3. 시작 → 장면마다 대사 읽기(한 줄에 1.5초) → 선택(2초) → 결과 보기(3초), 합류 장면은 자동 진행
4. 엔딩 → 엔딩 도감 / 30%는 같은 작품을 한 번 더 플레이
- 쉬는 시간은 ±30% 무작위, `THINK` 배율로 조절. 한 번 플레이가 1~2분
- `step`: 동시에 플레이 중인 사람 **50 → 100 → 200 → 400명**, 단계마다 2분 유지 (약 12분)
- `THINK=0.1`: 쉬는 시간을 10분의 1로 → 서버가 바쁜 조건 (코어 1개에서 초당 약 200건)
- `smoke`: 5명 3분 (스크립트 점검용)

## 실행
```bash
export ADMIN_PASSWORD_HASH=$(htpasswd -bnBC 10 "" loadtest-pass | tr -d ':\n' | sed 's/^\$2y/$2a/')
docker compose -f loadtest/compose.yaml up -d --build      # CPUSET=0-1 을 앞에 붙이면 코어 2개
python3 loadtest/seed.py --history 100000
loadtest/run.sh step                                       # 또는 smoke
docker compose -f loadtest/compose.yaml down               # 데이터는 tmpfs라 같이 사라짐
```
- 결과 원본은 `loadtest/results/`(git에 넣지 않음): k6 요약, 5초마다 컨테이너 CPU·메모리, DB 시간을 가장 많이 쓴 쿼리 10개(performance_schema)

## 볼 것
- 요청 종류별 p50·p95·p99, 실패율, 초당 요청 수 (k6)
- 단계가 올라갈 때 **처음 느려지는 요청**과 그때의 CPU(API·MySQL 합이 코어 수 × 100% 근처인지)
- DB 시간을 가장 많이 쓴 쿼리, 읽은 행 수(`rows_examined`), 인덱스를 안 쓴 횟수
- 목표 수치(예: p95 몇 ms 이하)는 정하지 않았습니다 [ ]. 처음 결과를 보고 정합니다

## 점검 실행 (smoke, 2026-12-07, `CPUSET=0`, 이력 세션 10만 개)
스크립트가 끝까지 도는지 확인한 실행이라 성능 결론에는 쓰지 않습니다.
- 5명 3분, 요청 160건, 실패 0건, 끝까지 플레이 11번
- 벌써 보이는 것: 엔딩 분포를 세는 쿼리(`SELECT COUNT … FROM play_session WHERE episode_id = ? AND ending_scene_id …`)가 **한 번에 약 4만 행을 읽음**(12번에 48만 행, 평균 11ms). 인덱스 `(episode_id, ending_scene_id)`는 쓰지만 회차의 세션을 전부 세기 때문. 사람이 늘면 가장 먼저 커질 후보 → 본 실행에서 확인

## 결과
- [엔딩 분포를 요청마다 세지 않기 (2026-12-07)](../04-operations/2026-12-ending-stat-tuning.md): 두 번 평균 초당 처리 +21%, p95 1,412 → 437ms (쉬는 시간 0.1배, 코어 1개)
- [추가만 하는 로그를 다시 쓰지 않기 (2026-12-07)](../04-operations/2026-12-event-log-immutable.md): `event_log` INSERT 직후 UPDATE 약 6~7만 번 → 0. 응답 시간 차이는 흔들림보다 작아 결론으로 쓰지 않음
- 사람 속도(`THINK=1`)로는 서버가 한가해 응답 시간 차이가 흔들림에 묻힘 → 응답 시간 비교는 `THINK=0.1 loadtest/run.sh step`으로
