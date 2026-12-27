#!/usr/bin/env bash
# 서버에서 새 버전으로 교체하고, 뜨지 않으면 이전 버전으로 되돌림 (deploy.md "배포 실패 때 자동 되돌리기")
# GitHub Actions(deploy.yml)가 새 파일을 ~/your-next-cut/incoming/에 올리고 실행: bash incoming/deploy.sh v1.2.3
# 끝나는 값: 0 = 새 버전이 뜸, 1 = 실패 (되돌렸어도 1. 배포는 실패했으므로 Actions에 빨간불로 보이게)
set -euo pipefail
cd "$(dirname "$0")/.."

TAG=${1:?버전이 필요함 (예: v1.2.3)}
PREV=$(cat current-tag 2>/dev/null || true)
# API가 뜨기를 기다리는 최대 시간(초)
HEALTH_TIMEOUT=${HEALTH_TIMEOUT:-180}

# compose.yaml이 IMAGE_TAG를 요구하므로 이 뒤의 compose 명령(exec·logs)도 같은 값을 씀
switch_to() {
  export IMAGE_TAG=$1
  docker compose up -d --remove-orphans
}

restart_count() {
  local id
  id=$(docker compose ps -aq api) && [ -n "$id" ] && docker inspect -f '{{.RestartCount}}' "$id"
}

# nginx 컨테이너 안에서 API를 불러 봄: nginx·API·DB가 모두 살아 있어야 통과
healthy() {
  local deadline=$((SECONDS + HEALTH_TIMEOUT)) before now
  before=$(restart_count) || before=0
  while [ "$SECONDS" -lt "$deadline" ]; do
    # -T 5: 연결만 되고 답이 없는 API에 붙잡혀 있지 않게
    if docker compose exec -T web wget -T 5 -qO /dev/null http://api:8080/api/genres 2>/dev/null; then
      return 0
    fi
    # 죽었다 켜지기를 되풀이하면 끝까지 기다려도 뜨지 않으므로 바로 실패로 봄 (멈춘 시간을 줄임)
    now=$(restart_count) || now=$before
    if [ "$((now - before))" -ge 2 ]; then
      echo "API가 켜지자마자 계속 죽음 (재시작 $((now - before))번)" >&2
      return 1
    fi
    sleep 2
  done
  echo "API가 ${HEALTH_TIMEOUT}초 안에 뜨지 않음" >&2
  return 1
}

has_images() {
  docker image inspect "your-next-cut-api:$1" "your-next-cut-web:$1" >/dev/null 2>&1
}

# 직접 되돌릴 때 쓰도록 최근 3개 버전만 남기고 지움
clean_old_images() {
  local repo
  for repo in your-next-cut-api your-next-cut-web; do
    docker images "$repo" --format '{{.CreatedAt}}\t{{.Repository}}:{{.Tag}}' | sort -r | tail -n +4 | cut -f2 | xargs -r docker rmi
  done
}

# 여기까지(파일 확인·이미지 넣기)는 실패해도 떠 있는 버전에 영향 없음
if [ -f incoming/images.tar.gz ]; then
  gunzip -c incoming/images.tar.gz | docker load
  rm incoming/images.tar.gz
fi
has_images "$TAG" || { echo "$TAG 이미지가 없음. 바꾸지 않고 끝냄" >&2; exit 1; }

# 이미지만 되돌리면 옛 버전이 새 설정으로 뜨므로 compose.yaml도 이전 것을 남겨 둠
if [ -f compose.yaml ]; then cp compose.yaml compose.prev.yaml; fi
cp incoming/compose.yaml compose.yaml

if switch_to "$TAG" && healthy; then
  # 확인한 뒤에 적음: 실패한 버전이 "지금 버전"으로 남지 않게
  echo "$TAG" > current-tag
  cp incoming/backup.sh backup.sh && chmod +x backup.sh
  echo "배포 완료: $TAG"
  clean_old_images || echo "옛 이미지를 지우지 못함 (배포는 됨)" >&2
  exit 0
fi

echo "배포 실패: $TAG" >&2
docker compose logs --tail 100 api >&2 || true

if [ -z "$PREV" ] || [ "$PREV" = "$TAG" ] || [ ! -f compose.prev.yaml ] || ! has_images "$PREV"; then
  echo "되돌릴 이전 버전이 없음. 직접 확인 필요 (deploy.md)" >&2
  exit 1
fi

echo "이전 버전으로 되돌림: $PREV" >&2
cp compose.prev.yaml compose.yaml
if switch_to "$PREV" && healthy; then
  echo "되돌리기 완료: $TAG 실패, 지금 버전은 $PREV" >&2
  # 뜨지 않는 버전이 "최근 3개" 자리를 차지하지 않게
  docker rmi "your-next-cut-api:$TAG" "your-next-cut-web:$TAG" >/dev/null || true
else
  docker compose logs --tail 100 api >&2 || true
  echo "되돌리기도 실패. 사이트가 멈춰 있음, 직접 확인 필요 (deploy.md)" >&2
fi
exit 1
