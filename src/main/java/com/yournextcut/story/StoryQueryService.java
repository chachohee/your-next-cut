package com.yournextcut.story;

import com.yournextcut.genre.Genre;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.global.media.MediaUrlResolver;
import com.yournextcut.play.PlaySessionRepository;
import com.yournextcut.play.dto.EpisodeEndingCount;
import com.yournextcut.purchase.PurchaseQuery;
import com.yournextcut.story.dto.StoryDetailResponse;
import com.yournextcut.story.dto.StoryDetailResponse.EpisodeSummary;
import com.yournextcut.story.dto.StoryEpisodeStats;
import com.yournextcut.story.dto.StorySummaryResponse;
import com.yournextcut.play.dto.StoryPlayerCount;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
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
    private final PurchaseQuery purchaseQuery;

    /** NEW: 첫 회차를 공개하고 이 기간 안 */
    static final Duration NEW_PERIOD = Duration.ofDays(7);
    /** HOT: 이 기간 동안 플레이한 사람 수 상위 HOT_LIMIT개. 한 명이라도 플레이했으면 후보 (처음엔 10명 이상이었으나 사용자 요청으로 뺌, 2026-12-13) */
    static final Duration HOT_PERIOD = Duration.ofDays(7);
    static final int HOT_LIMIT = 2;
    static final long HOT_MIN_PLAYERS = 1;

    /**
     * 공개 작품 목록. 홈 대표로 지정한 작품이 맨 앞(큰 카드), 나머지는 최신순.
     * HOT은 장르 필터와 관계없이 전체 공개 작품 기준 (장르를 골라도 같은 작품에 붙음)
     */
    public List<StorySummaryResponse> findStories(@Nullable String genreCode, LocalDateTime now) {
        List<Story> stories = storyRepository.findAllWithGenres(PublishStatus.PUBLISHED, genreCode);
        if (stories.isEmpty()) {
            return List.of();
        }
        Set<Long> hotIds = playSessionRepository
                .findTopStoriesByPlayers(now.minus(HOT_PERIOD), HOT_MIN_PLAYERS, Limit.of(HOT_LIMIT))
                .stream()
                .map(StoryPlayerCount::storyId)
                .collect(Collectors.toSet());
        LocalDateTime newSince = now.minus(NEW_PERIOD);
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
                            stats.endingCount(),
                            story.isFeatured(),
                            stats.firstPublishedAt() != null && stats.firstPublishedAt().isAfter(newSince),
                            hotIds.contains(story.getId()));
                })
                // 정렬이 안정적이라 대표만 앞으로 가고 나머지는 최신순 그대로
                .sorted(Comparator.comparing(StorySummaryResponse::featured).reversed())
                .toList();
    }

    public StoryDetailResponse findStory(Long storyId, @Nullable UUID visitorId) {
        Story story = storyRepository.findWithGenres(storyId, PublishStatus.PUBLISHED)
                .orElseThrow(() -> new BusinessException(ErrorCode.STORY_NOT_FOUND));
        List<Episode> episodes = episodeRepository.findByStoryIdAndStatusOrderByEpisodeNo(
                storyId, PublishStatus.PUBLISHED);
        Map<Long, Long> myEndings = countMyEndings(visitorId, episodes);
        // 유료 회차가 없는 작품(지금 대부분)은 구매 기록을 조회하지 않음
        Set<Long> purchased = episodes.stream().allMatch(Episode::isFree)
                ? Set.of()
                : purchaseQuery.purchasedEpisodeIds(visitorId, storyId);

        List<EpisodeSummary> episodeSummaries = episodes.stream()
                .map(episode -> new EpisodeSummary(
                        episode.getId(),
                        episode.getEpisodeNo(),
                        episode.getTitle(),
                        episode.isFree(),
                        episode.getPointPrice(),
                        purchased.contains(episode.getId()),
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
