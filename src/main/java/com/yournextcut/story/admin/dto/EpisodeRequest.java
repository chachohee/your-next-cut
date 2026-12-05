package com.yournextcut.story.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 회차 번호는 받지 않음: 서버가 마지막 번호 + 1로 정함 */
public record EpisodeRequest(@NotBlank @Size(max = 100) String title) {
}
