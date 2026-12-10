#!/usr/bin/env bash
# DB 백업: 매일 서버의 cron이 실행 (deploy.md). 서버에 7일치, R2(2단계 S3)의 backups/에 보관(수명 주기 30일)
# 서버가 통째로 사라져도(무료 서버 회수 등) R2에서 되살릴 수 있게 서버 밖에도 둠
set -euo pipefail
cd "$(dirname "$0")"
# 덤프에 회원·플레이 기록이 들어 있어 나만 읽게 (폴더 700, 파일 600)
umask 077
# compose.yaml이 이미지 버전을 요구함. 지금 떠 있는 버전은 배포가 current-tag에 남김
export IMAGE_TAG="${IMAGE_TAG:-$(cat current-tag)}"

mkdir -p backups
name="your_next_cut-$(date +%Y%m%d-%H%M).sql.gz"
# 중간에 실패해도 반쯤 쓴 파일이 남지 않게 (끝까지 되면 이미 이름을 바꿔서 지울 게 없음)
trap 'rm -f "backups/$name.part"' EXIT

# --single-transaction: 서비스를 멈추지 않고 한 시점의 데이터로 (InnoDB)
# 비밀번호는 컨테이너 안의 환경 변수로만 씀 (명령줄·로그에 남지 않게)
docker compose exec -T mysql sh -c \
  'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction --routines --triggers --no-tablespaces your_next_cut 2>/dev/null' \
  | gzip > "backups/$name.part"
# 덤프가 끝까지 됐는지 확인 (mysqldump는 성공하면 마지막 줄에 "Dump completed"를 씀)
last_line=$(gzip -dc "backups/$name.part" | tail -1)
if [[ "$last_line" != *"Dump completed"* ]]; then
  echo "백업 실패: 덤프가 끝까지 되지 않음" >&2
  exit 1
fi
mv "backups/$name.part" "backups/$name"
find backups -name 'your_next_cut-*.sql.gz' -mtime +6 -delete

bucket=$(grep -E '^STORAGE_BUCKET=' .env | cut -d= -f2- | tr -d "'\"" || true)
if [ -n "$bucket" ]; then
  docker compose --profile tools run --rm -T backup-upload s3 cp "/backups/$name" "s3://$bucket/backups/$name" --only-show-errors
fi
echo "백업 완료: $name"
