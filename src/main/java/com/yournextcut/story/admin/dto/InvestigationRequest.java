package com.yournextcut.story.admin.dto;

import com.yournextcut.global.media.MediaKeys;
import com.yournextcut.story.AnswerType;
import com.yournextcut.story.Hotspot;
import com.yournextcut.story.SceneLock;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 조사 장면 저장 (api.md 4.1-1). 장면의 단서 목록과 자물쇠를 통째로 보냄. 자물쇠가 없으면 lock = null.
 * 좌표는 그림 기준 % (0~100)
 */
public record InvestigationRequest(
        @NotNull @Size(max = 20) List<@Valid @NotNull HotspotRequest> hotspots,
        @Nullable @Valid LockRequest lock) {

    public record HotspotRequest(
            @NotBlank @Size(max = 50) String label,
            @DecimalMin("0") @DecimalMax("100") double x,
            @DecimalMin("0") @DecimalMax("100") double y,
            @DecimalMin("1") @DecimalMax("100") double width,
            @DecimalMin("1") @DecimalMax("100") double height,
            @Nullable @Pattern(regexp = MediaKeys.SCENE_IMAGE, message = "scenes/이름.webp|png|jpg 형식 (확대 그림은 이미지만)")
            String mediaKey,
            @Nullable @Size(max = 500) String text) {

        public Hotspot toHotspot() {
            return new Hotspot(label, x, y, width, height, mediaKey, text);
        }
    }

    public record LockRequest(
            @NotNull AnswerType answerType,
            @NotBlank @Size(max = 30) String answer,
            @NotBlank @Size(max = 100) String prompt,
            @DecimalMin("0") @DecimalMax("100") double x,
            @DecimalMin("0") @DecimalMax("100") double y,
            @DecimalMin("1") @DecimalMax("100") double width,
            @DecimalMin("1") @DecimalMax("100") double height,
            @NotNull @Size(max = 5) List<@NotBlank @Size(max = 300) String> hints) {

        public SceneLock toLock() {
            return new SceneLock(answerType, answer, prompt, x, y, width, height, hints);
        }
    }
}
