package com.yournextcut.story;

import com.yournextcut.genre.Genre;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.global.media.MediaUrlResolver;
import com.yournextcut.play.PlaySessionRepository;
import com.yournextcut.play.dto.EpisodeEndingCount;
import com.yournextcut.story.dto.StoryDetailResponse;
import com.yournextcut.story.dto.StoryDetailResponse.EpisodeSummary;
import com.yournextcut.story.dto.StoryEpisodeStats;
import com.yournextcut.story.dto.StorySummaryResponse;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 사용자 화면의 작품 조회. 공개(PUBLISHED)된 작품·회차만 보여줌.
 * 연관 데이터는 작품마다 따로 조회하지 않고 IN 쿼리로 한 번에 가져와 조립 (목록 2번, 상세 2~3번)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StoryQueryService {

    private final StoryRepository storyRepository;
    private final EpisodeRepository episodeRepository;
    private final PlaySessionRepository playSessionRepository;
    private final MediaUrlResolver mediaUrlResolver;

    public List<StorySummaryResponse> findStories(@Nullable String genreCode) {
        List<Story> stories = storyRepository.findAllWithGenres(PublishStatus.PUBLISHED, genreCode);
        if (stories.isEmpty()) {
            return List.of();
        }
        Map<Long, StoryEpisodeStats> statsByStory = episodeRepository
                .findStatsByStoryIds(stories.stream().map(Story::getId).toList(), PublishStatus.PUBLISHED)
                .stream()
                .collect(Collectors.toMap(StoryEpisodeStats::storyId, Function.identity()));

        return stories.stream()
                .map(story -> {
                    StoryEpisodeStats stats = statsByStory.getOrDefault(story.getId(),
                            StoryEpisodeStats.empty(story.getId()));
                    return new StorySummaryResponse(
                            story.getId(),
                            story.getTitle(),
                            story.getLogline(),
                            mediaUrlResolver.toUrl(story.getCoverKey()),
                            story.getPrimaryGenre().getCode(),
                            genreCodes(story),
                            stats.episodeCount(),
                            stats.choiceCount(),
                            stats.endingCount());
                })
                .toList();
    }

    public StoryDetailResponse findStory(Long storyId, @Nullable UUID visitorId) {
        Story story = storyRepository.findWithGenres(storyId, PublishStatus.PUBLISHED)
                .orElseThrow(() -> new BusinessException(ErrorCode.STORY_NOT_FOUND));
        List<Episode> episodes = episodeRepository.findByStoryIdAndStatusOrderByEpisodeNo(
                storyId, PublishStatus.PUBLISHED);
        Map<Long, Long> myEndings = countMyEndings(visitorId, episodes);

        List<EpisodeSummary> episodeSummaries = episodes.stream()
                .map(episode -> new EpisodeSummary(
                        episode.getId(),
                        episode.getEpisodeNo(),
                        episode.getTitle(),
                        episode.getChoiceCount(),
                        episode.getEndingCount(),
                        visitorId == null ? null : myEndings.getOrDefault(episode.getId(), 0L)))
                .toList();

        return new StoryDetailResponse(
                story.getId(),
                story.getTitle(),
                story.getLogline(),
                mediaUrlResolver.toUrl(story.getCoverKey()),
                story.getPrimaryGenre().getCode(),
                genreCodes(story),
                episodeSummaries);
    }

    private Map<Long, Long> countMyEndings(@Nullable UUID visitorId, List<Episode> episodes) {
        if (visitorId == null || episodes.isEmpty()) {
            return Map.of();
        }
        return playSessionRepository.countMyEndings(visitorId, episodes.stream().map(Episode::getId).toList())
                .stream()
                .collect(Collectors.toMap(EpisodeEndingCount::episodeId, EpisodeEndingCount::endingCount));
    }

    /** 장르 태그는 장르 정렬 순서대로 */
    private List<String> genreCodes(Story story) {
        return story.getGenres().stream()
                .sorted(Comparator.comparingInt(Genre::getSortOrder))
                .map(Genre::getCode)
                .toList();
    }
}
