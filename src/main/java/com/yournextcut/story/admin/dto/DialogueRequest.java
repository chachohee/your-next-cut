package com.yournextcut.story.admin.dto;

import com.yournextcut.story.DialogueLine;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** speaker가 없으면 내레이션 */
public record DialogueRequest(@Nullable @Size(max = 30) String speaker, @NotBlank @Size(max = 500) String text) {

    public DialogueLine toLine() {
        return new DialogueLine(speaker, text);
    }
}
