package com.yournextcut.story.dto;

import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

/** 작품별 공개 회차 집계. firstPublishedAt = 처음 공개한 회차의 공개 시각 (NEW 표시) */
public record StoryEpisodeStats(Long storyId, long episodeCount, long choiceCount, long endingCount,
                                @Nullable LocalDateTime firstPublishedAt) {

    public static StoryEpisodeStats empty(Long storyId) {
        return new StoryEpisodeStats(storyId, 0, 0, 0, null);
    }
}
