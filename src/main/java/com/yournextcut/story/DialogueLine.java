package com.yournextcut.story;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/**
 * 대사 한 줄. speaker가 null이면 지문(나레이션).
 * mediaKey: 이 줄부터 바꿔 보여줄 그림 (scenes/….webp). null이면 앞 줄의 그림, 앞에도 없으면 장면 그림을 그대로 씀.
 * 한 장면의 대사가 길어도 그림이 멈춰 있지 않게, 장면 안에서 컷을 바꾸려고 둠.
 * audioKey: 이 줄의 음성 (scenes/….m4a|mp3, 2026-12-13). 줄마다 따로라 앞 줄 것을 이어 쓰지 않음.
 * effect: 대사 카드 대신 보여줄 연출 (2026-12-31). null이면 보통 대사
 * DB에는 대사 JSON 안에 들어가므로 마이그레이션 없음 (없으면 JSON에 쓰지 않음)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DialogueLine(@Nullable String speaker, String text, @Nullable String mediaKey, @Nullable String audioKey,
                           @Nullable LineEffect effect) {

    public DialogueLine(@Nullable String speaker, String text) {
        this(speaker, text, null, null, null);
    }

    public DialogueLine(@Nullable String speaker, String text, @Nullable String mediaKey) {
        this(speaker, text, mediaKey, null, null);
    }

    public DialogueLine(@Nullable String speaker, String text, @Nullable String mediaKey, @Nullable String audioKey) {
        this(speaker, text, mediaKey, audioKey, null);
    }
}
