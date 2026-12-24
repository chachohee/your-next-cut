package com.yournextcut.push.admin.dto;

/** 보내기 전 확인: 서버가 붙일 문구까지 포함한 실제 제목·본문, 받을 기기 수, 지금 보낼 수 있는지(광고성 야간) */
public record PushPreviewResponse(String title, String body, int targets, boolean quietHours) {
}
