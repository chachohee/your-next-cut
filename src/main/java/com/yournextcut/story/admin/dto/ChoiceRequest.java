package com.yournextcut.story.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 버튼 글자(A, B)와 순서는 받지 않음: 서버가 순서대로 매김 */
public record ChoiceRequest(@NotNull Long toSceneId, @NotBlank @Size(max = 100) String label) {
}
