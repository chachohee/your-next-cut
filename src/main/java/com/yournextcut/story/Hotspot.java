package com.yournextcut.story;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/**
 * 조사 장면 그림 속 단서 영역. 좌표는 그림 기준 % (0~100, 왼쪽 위 기준) → 화면 크기와 관계없이 같은 자리.
 * text: 단서 글. AI 그림이 숫자·글자를 정확히 못 그려서, 정답에 필요한 정보는 그림이 아니라 여기에 둠
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Hotspot(String label, double x, double y, double width, double height,
                      @Nullable String mediaKey, @Nullable String text) {
}
