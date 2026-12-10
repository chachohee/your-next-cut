package com.yournextcut.ending.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.yournextcut.story.EndingResult;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 엔딩 도감 (api.md 3.10) */
public record EndingCollectionResponse(
        Long storyId,
        int found,
        int total,
        long totalPlays,
        List<EndingEntry> endings) {

    /**
     * 본 엔딩은 제목·썸네일·판정을, 못 본 엔딩은 힌트만 내림 (스포일러 방지: 못 본 엔딩의 내용은 응답에 아예 넣지 않음).
     * 값이 없는 필드는 JSON에서 생략
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record EndingEntry(
            int episodeNo,
            String code,
            boolean found,
            @Nullable String title,
            @Nullable String thumbnailUrl,
            @Nullable EndingResult result,
            @Nullable String hint,
            boolean hidden,
            int reachedPercent) {
    }
}
