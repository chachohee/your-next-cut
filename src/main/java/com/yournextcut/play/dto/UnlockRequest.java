package com.yournextcut.play.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 자물쇠에 넣어 본 답. 맞는지는 서버가 장면의 정답과 비교함 */
public record UnlockRequest(@NotNull @Size(max = 100) String answer) {
}
