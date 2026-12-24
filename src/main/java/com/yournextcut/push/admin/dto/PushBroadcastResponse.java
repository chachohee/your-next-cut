package com.yournextcut.push.admin.dto;

import java.time.LocalDateTime;

/** 보낸 알림 한 건: 실제 문구와 결과 수 */
public record PushBroadcastResponse(long id, String kind, String title, String body, String url, String sentBy,
                                    int targets, int sent, int gone, int failed, LocalDateTime createdAt) {
}
