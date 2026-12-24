package com.yournextcut.push.dto;

import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

/** 이 기기에서 켠 알림 종류와 광고성 알림 동의 시각 */
public record PushSettingsResponse(boolean notice, boolean newStory, boolean attendance,
                                   @Nullable LocalDateTime marketingAgreedAt) {
}
