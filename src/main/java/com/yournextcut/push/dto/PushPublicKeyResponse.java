package com.yournextcut.push.dto;

/** 브라우저 pushManager.subscribe의 applicationServerKey (VAPID 공개 키, base64url) */
public record PushPublicKeyResponse(String publicKey) {
}
