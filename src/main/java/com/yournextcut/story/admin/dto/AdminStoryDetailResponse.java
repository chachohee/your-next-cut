package com.yournextcut.story.admin.dto;

import com.yournextcut.story.Episode;
import com.yournextcut.story.PublishStatus;
import com.yournextcut.story.Story;
import java.time.LocalDateTime;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record AdminStoryDetailResponse(
        Long id,
        String title,
        String logline,
        @Nullable String coverKey,
        @Nullable String coverUrl,
        PublishStatus status,
        boolean featured,
        String primaryGenreCode,
        List<String> genreCodes,
        List<EpisodeItem> episodes) {

    public static AdminStoryDetailResponse of(Story story, List<Episode> episodes, @Nullable String coverUrl) {
        return new AdminStoryDetailResponse(story.getId(), story.getTitle(), story.getLogline(),
                story.getCoverKey(), coverUrl, story.getStatus(), story.isFeatured(),
                story.getPrimaryGenre().getCode(), AdminStorySummaryResponse.genreCodes(story),
                episodes.stream().map(EpisodeItem::from).toList());
    }

    public record EpisodeItem(Long id, int episodeNo, String title, PublishStatus status,
                              @Nullable LocalDateTime publishedAt) {

        public static EpisodeItem from(Episode episode) {
            return new EpisodeItem(episode.getId(), episode.getEpisodeNo(), episode.getTitle(),
                    episode.getStatus(), episode.getPublishedAt());
        }
    }
}
