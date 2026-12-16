package com.yournextcut.story.admin.dto;

import com.yournextcut.story.EndingResult;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * title·hint는 문구, result·hidden·episodeEnd는 구조(엔딩 판정·도감 표시·다음 화 연결)라 공개 뒤에는 못 바꿈.
 * episodeEnd: 회차 결말(다음 화에 계속)이면 true, 최종 엔딩이면 false (P-22, 보내지 않으면 false)
 */
public record EndingRequest(
        @NotBlank @Size(max = 100) String title,
        @Nullable @Size(max = 255) String hint,
        @Nullable EndingResult result,
        boolean hidden,
        @Nullable Boolean episodeEnd) {

    /** 보내지 않으면(지금까지의 화면·요청) 최종 엔딩 */
    public boolean isEpisodeEnd() {
        return Boolean.TRUE.equals(episodeEnd);
    }
}
