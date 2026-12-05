package com.yournextcut.story.admin.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/** 장면의 선택지 id를 원하는 순서대로 전부 */
public record ChoiceOrderRequest(@NotEmpty List<Long> choiceIds) {
}
