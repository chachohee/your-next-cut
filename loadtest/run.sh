#!/usr/bin/env bash
# 부하 테스트 한 번 돌리기 (레포 루트에서): loadtest/run.sh [step|smoke]
# 1) MySQL 쿼리 통계 초기화 2) 컨테이너 CPU·메모리를 5초마다 기록 3) k6 4) 가장 오래 걸린 쿼리 10개
# 구성은 미리 띄워 둠: docker compose -f loadtest/compose.yaml up -d --build && python3 loadtest/seed.py --history N
set -euo pipefail
PROFILE=${1:-step}
STAMP=$(date +%Y%m%d%H%M)
OUT=loadtest/results
mkdir -p "$OUT"
MYSQL=(docker exec -i ync-loadtest-mysql-1 mysql -uroot -ploadtest-root --default-character-set=utf8mb4 your_next_cut)

"${MYSQL[@]}" -e "CALL sys.ps_truncate_all_tables(FALSE)" > /dev/null 2>&1

# 컨테이너 사용량 (API·MySQL이 코어 하나를 나눠 쓰면 CPU 합이 100% 근처에서 막힘)
( while true; do
    docker stats --no-stream --format "$(date +%H:%M:%S),{{.Name}},{{.CPUPerc}},{{.MemUsage}}" ync-loadtest-api-1 ync-loadtest-mysql-1
    sleep 5
  done ) > "$OUT/$PROFILE-$STAMP-stats.csv" &
STATS=$!
trap 'kill $STATS 2>/dev/null' EXIT

# THINK: 쉬는 시간 배율 (1 = 사람이 읽는 속도, 0.1 = 몰아치기)
k6 run -e PROFILE="$PROFILE" -e STAMP="$STAMP" -e THINK="${THINK:-1}" --quiet loadtest/player.js | tee "$OUT/$PROFILE-$STAMP-k6.txt"

"${MYSQL[@]}" < loadtest/top-queries.sql 2>/dev/null | tee "$OUT/$PROFILE-$STAMP-queries.txt"
echo "결과: $OUT/$PROFILE-$STAMP-*"
