package com.yournextcut.story.dto;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** 작품 상세 (api.md 3.5) */
public record StoryDetailResponse(
        Long id,
        String title,
        String logline,
        @Nullable String coverUrl,
        String primaryGenre,
        List<String> genres,
        List<EpisodeSummary> episodes) {

    /** myEndingCount: 내가 본 엔딩 수. 방문자 헤더가 없으면 null */
    public record EpisodeSummary(
            Long id,
            int episodeNo,
            String title,
            int choiceCount,
            int endingCount,
            @Nullable Long myEndingCount) {
    }
}
