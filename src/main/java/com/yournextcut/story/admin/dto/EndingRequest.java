package com.yournextcut.story.admin.dto;

import com.yournextcut.story.EndingResult;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** title·hint는 문구, result·hidden은 구조(엔딩 판정·도감 표시)라 공개 뒤에는 못 바꿈 */
public record EndingRequest(
        @NotBlank @Size(max = 100) String title,
        @Nullable @Size(max = 255) String hint,
        @Nullable EndingResult result,
        boolean hidden) {
}
