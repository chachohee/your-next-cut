package com.yournextcut.story.dto;

/** 작품별 공개 회차 집계 */
public record StoryEpisodeStats(Long storyId, long episodeCount, long choiceCount, long endingCount) {

    public static StoryEpisodeStats empty(Long storyId) {
        return new StoryEpisodeStats(storyId, 0, 0, 0);
    }
}
