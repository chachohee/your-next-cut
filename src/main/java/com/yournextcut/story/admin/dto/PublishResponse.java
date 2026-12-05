package com.yournextcut.story.admin.dto;

import com.yournextcut.story.Episode;
import com.yournextcut.story.PublishStatus;
import java.time.LocalDateTime;

public record PublishResponse(Long episodeId, PublishStatus status, LocalDateTime publishedAt,
                              int choiceCount, int endingCount) {

    public static PublishResponse from(Episode episode) {
        return new PublishResponse(episode.getId(), episode.getStatus(), episode.getPublishedAt(),
                episode.getChoiceCount(), episode.getEndingCount());
    }
}
