package com.yournextcut.story.admin.dto;

import com.yournextcut.genre.Genre;
import com.yournextcut.story.PublishStatus;
import com.yournextcut.story.Story;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public record AdminStorySummaryResponse(
        Long id,
        String title,
        PublishStatus status,
        String primaryGenreCode,
        List<String> genreCodes,
        long episodeCount,
        long publishedEpisodeCount,
        LocalDateTime updatedAt) {

    public static AdminStorySummaryResponse of(Story story, AdminEpisodeCount count) {
        return new AdminStorySummaryResponse(story.getId(), story.getTitle(), story.getStatus(),
                story.getPrimaryGenre().getCode(), genreCodes(story),
                count == null ? 0 : count.total(), count == null ? 0 : count.published(), story.getUpdatedAt());
    }

    static List<String> genreCodes(Story story) {
        return story.getGenres().stream()
                .sorted(Comparator.comparingInt(Genre::getSortOrder))
                .map(Genre::getCode)
                .toList();
    }
}
