package com.yournextcut.push.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 이 기기의 알림 설정 (api.md 3.21). 브라우저 pushManager.subscribe 결과 + 받을 종류.
 * 셋 다 끄면 구독을 지움. 광고성(newStory·attendance)을 켜려면 agreeMarketing=true
 */
public record PushSubscriptionRequest(
        @NotBlank @Size(max = 2048) String endpoint,
        @NotBlank @Size(max = 100) String p256dh,
        @NotBlank @Size(max = 50) String auth,
        boolean notice,
        boolean newStory,
        boolean attendance,
        boolean agreeMarketing) {
}
