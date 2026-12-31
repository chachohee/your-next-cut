package com.yournextcut.story.admin.dto;

import com.yournextcut.global.media.MediaKeys;
import com.yournextcut.story.DialogueLine;
import com.yournextcut.story.LineEffect;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** speaker가 없으면 내레이션. mediaKey는 이 줄부터 바꿔 보여줄 그림 (없으면 앞 그림 그대로), audioKey는 이 줄의 음성, effect는 연출 (없으면 보통 대사) */
public record DialogueRequest(
        @Nullable @Size(max = 30) String speaker,
        @NotBlank @Size(max = 500) String text,
        @Nullable @Pattern(regexp = MediaKeys.SCENE_IMAGE, message = "scenes/이름.webp|png|jpg 형식 (대사 그림은 이미지만)")
        String mediaKey,
        @Nullable @Pattern(regexp = MediaKeys.SCENE_AUDIO, message = "scenes/이름.m4a|mp3 형식")
        String audioKey,
        @Nullable LineEffect effect) {

    public DialogueLine toLine() {
        return new DialogueLine(speaker, text, mediaKey, audioKey, effect);
    }
}
