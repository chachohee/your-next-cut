package com.yournextcut.story;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/**
 * 대사 한 줄. speaker가 null이면 지문(나레이션).
 * mediaKey: 이 줄부터 바꿔 보여줄 그림 (scenes/….webp). null이면 앞 줄의 그림, 앞에도 없으면 장면 그림을 그대로 씀.
 * 한 장면의 대사가 길어도 그림이 멈춰 있지 않게, 장면 안에서 컷을 바꾸려고 둠
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DialogueLine(@Nullable String speaker, String text, @Nullable String mediaKey) {

    public DialogueLine(@Nullable String speaker, String text) {
        this(speaker, text, null);
    }
}
