#!/usr/bin/env bash
# 새 서버(AWS Lightsail Ubuntu 24.04)를 처음 한 번 준비 (deploy.md "처음 한 번" 3번). 여러 번 돌려도 같은 결과
#   내 컴퓨터에서: ssh -i ~/.ssh/yournextcut_server ubuntu@(서버 IP) 'bash -s' < deploy/setup-server.sh
# 하는 일: Docker 설치, 스왑, 서버 안 방화벽 확인, 시간대(백업 cron 시각 기준), 앱 폴더
set -euo pipefail

echo "== 시간대: Asia/Seoul (cron·로그 시각을 한국 시간으로)"
sudo timedatectl set-timezone Asia/Seoul

echo "== Docker (공식 apt 저장소)"
if ! command -v docker >/dev/null; then
  sudo apt-get update -q
  sudo apt-get install -yq ca-certificates curl
  sudo install -m 0755 -d /etc/apt/keyrings
  sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
  sudo chmod a+r /etc/apt/keyrings/docker.asc
  # shellcheck disable=SC1091  # 서버에만 있는 파일
  codename=$(. /etc/os-release && echo "${UBUNTU_CODENAME:-$VERSION_CODENAME}")
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $codename stable" \
    | sudo tee /etc/apt/sources.list.d/docker.list >/dev/null
  sudo apt-get update -q
  sudo apt-get install -yq docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
fi
# sudo 없이 docker 명령 (배포 스크립트가 씀). 다시 로그인해야 적용
sudo usermod -aG docker "$USER"

echo "== 스왑 2GB (메모리 2GB 서버에서 순간적으로 넘칠 때 프로세스가 죽지 않게)"
if ! sudo swapon --show | grep -q '/swapfile'; then
  if [ ! -f /swapfile ]; then
    sudo fallocate -l 2G /swapfile
    sudo chmod 600 /swapfile
    sudo mkswap /swapfile >/dev/null
  fi
  sudo swapon /swapfile
fi
grep -q '^/swapfile ' /etc/fstab || echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab >/dev/null
# 스왑은 비상용: 메모리가 거의 찼을 때만 쓰게
echo 'vm.swappiness=10' | sudo tee /etc/sysctl.d/99-your-next-cut.conf >/dev/null
sudo sysctl -q -p /etc/sysctl.d/99-your-next-cut.conf

echo "== 서버 안 방화벽: 443이 막혀 있으면 허용"
# 밖에서 들어오는 것은 Lightsail 방화벽이 거름(443은 Cloudflare IP 범위만, 80 닫음, deploy.md)
# Lightsail Ubuntu는 서버 안 방화벽이 비어 있어 할 일이 없음. 막는(REJECT) 규칙이 있는 이미지(예: Oracle)면 그 앞에 443 허용
if command -v iptables >/dev/null && sudo iptables -L INPUT --line-numbers | grep -q REJECT; then
  if ! sudo iptables -C INPUT -p tcp --dport 443 -m state --state NEW -j ACCEPT 2>/dev/null; then
    pos=$(sudo iptables -L INPUT --line-numbers | awk '/REJECT/ {print $1; exit}')
    sudo iptables -I INPUT "$pos" -p tcp --dport 443 -m state --state NEW -j ACCEPT
  fi
  if command -v netfilter-persistent >/dev/null; then
    sudo netfilter-persistent save >/dev/null   # 재부팅해도 유지
  fi
fi

echo "== 앱 폴더"
mkdir -p ~/your-next-cut/certs ~/your-next-cut/backups
chmod 700 ~/your-next-cut/certs

echo "== nginx 로그 90일 보관 (개인정보처리방침 2번: 서버 접속 기록 3개월)"
# 로그 폴더는 root 소유: 컨테이너의 nginx(root)가 쓰고, logrotate는 다른 사용자가 쓸 수 있는 폴더를 거부함
logs_dir="$HOME/your-next-cut/logs/nginx"
sudo mkdir -p "$logs_dir"
sudo chown root:root "$logs_dir"
sudo chmod 750 "$logs_dir"
# 하루마다 나눠(dateext) 90개까지, 90일 지난 파일은 지움. copytruncate: nginx를 다시 띄우지 않고 파일을 비움
sudo tee /etc/logrotate.d/your-next-cut >/dev/null <<EOF
$logs_dir/*.log {
    daily
    rotate 90
    maxage 90
    dateext
    compress
    delaycompress
    missingok
    notifempty
    copytruncate
}
EOF

echo
echo "끝. 다음 (deploy.md):"
echo "  1) 내 컴퓨터에서 .env 복사: scp -i ~/.ssh/yournextcut_server ~/yournextcut-server.env ubuntu@(IP):your-next-cut/.env"
echo "  2) Cloudflare 원본 인증서를 ~/your-next-cut/certs/origin.pem, origin.key로"
echo "  3) GitHub Actions 배포 (deploy.yml)"
