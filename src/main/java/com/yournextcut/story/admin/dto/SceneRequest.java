package com.yournextcut.story.admin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import com.yournextcut.global.media.MediaKeys;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 장면 추가·수정 공통. 에디터는 화면 값을 통째로 보냄.
 * 공개된 회차는 서버가 지금 값과 비교해 문구(summary, dialogue, 엔딩 title·hint)만 바뀌었을 때 통과
 *
 * @param nextSceneId 선택지 없이 자동으로 넘어갈 장면 (같은 회차)
 * @param mediaKey    scenes/….webp 형식 (MediaKeys.SCENE). 종류(이미지·영상)는 확장자로 서버가 정함
 * @param ending      엔딩 장면이면 값, 아니면 null
 */
public record SceneRequest(
        @NotNull @Pattern(regexp = "[A-Z0-9][A-Z0-9-]{0,19}", message = "영문 대문자·숫자·-로 20자까지 (예: S2-A)") String code,
        @Nullable @Size(max = 255) String summary,
        @NotNull @Size(max = 50) List<@Valid @NotNull DialogueRequest> dialogue,
        @Nullable @Pattern(regexp = MediaKeys.SCENE, message = "scenes/이름.webp|png|jpg|mp4 형식") String mediaKey,
        @Nullable Long nextSceneId,
        @Nullable @Valid EndingRequest ending) {
}
