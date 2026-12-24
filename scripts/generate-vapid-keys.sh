#!/usr/bin/env bash
# 웹 푸시 VAPID 키 쌍 만들기 (docs/02-design/web-push.md). openssl만 씀.
# 출력한 두 값을 서버 .env의 VAPID_PUBLIC_KEY, VAPID_PRIVATE_KEY에 넣음. 개인 키는 다른 곳에 남기지 않음.
# 한 번 만들면 바꾸지 않음: 키를 바꾸면 이미 알림을 켠 기기들은 다시 켜야 받음
set -euo pipefail

b64url() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }

pem=$(openssl ecparam -name prime256v1 -genkey -noout)
# 개인 키 DER(SEC1): 30 77 02 01 01 04 20 <32바이트 개인 키> ... → 8번째 바이트부터 32바이트
private=$(printf '%s\n' "$pem" | openssl ec -outform DER 2>/dev/null | tail -c +8 | head -c 32 | b64url)
# 공개 키 DER(SubjectPublicKeyInfo)의 끝 65바이트 = 04 || X || Y
public=$(printf '%s\n' "$pem" | openssl ec -pubout -outform DER 2>/dev/null | tail -c 65 | b64url)

echo "VAPID_PUBLIC_KEY=$public"
echo "VAPID_PRIVATE_KEY=$private"
