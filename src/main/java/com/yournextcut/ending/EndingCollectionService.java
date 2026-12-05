package com.yournextcut.ending;

import com.yournextcut.ending.dto.EndingCollectionResponse;
import com.yournextcut.ending.dto.EndingCollectionResponse.EndingEntry;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.global.media.MediaUrlResolver;
import com.yournextcut.play.PlaySessionRepository;
import com.yournextcut.play.dto.EndingReachCount;
import com.yournextcut.stat.Percentages;
import com.yournextcut.story.Episode;
import com.yournextcut.story.EpisodeRepository;
import com.yournextcut.story.PublishStatus;
import com.yournextcut.story.Scene;
import com.yournextcut.story.SceneRepository;
import com.yournextcut.story.StoryRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 엔딩 도감. 엔딩 장면, 내가 본 엔딩, 엔딩 분포를 각각 쿼리 한 번씩으로 가져와 조립 (회차·엔딩 수와 관계없이 쿼리 수 고정)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EndingCollectionService {

    private final StoryRepository storyRepository;
    private final EpisodeRepository episodeRepository;
    private final SceneRepository sceneRepository;
    private final PlaySessionRepository playSessionRepository;
    private final MediaUrlResolver mediaUrlResolver;

    public EndingCollectionResponse find(Long storyId, UUID visitorId) {
        if (!storyRepository.existsByIdAndStatus(storyId, PublishStatus.PUBLISHED)) {
            throw new BusinessException(ErrorCode.STORY_NOT_FOUND);
        }
        List<Long> episodeIds = episodeRepository
                .findByStoryIdAndStatusOrderByEpisodeNo(storyId, PublishStatus.PUBLISHED).stream()
                .map(Episode::getId)
                .toList();
        if (episodeIds.isEmpty()) {
            return new EndingCollectionResponse(storyId, 0, 0, 0, List.of());
        }

        List<Scene> endings = sceneRepository.findEndings(episodeIds);
        Set<Long> mine = new HashSet<>(playSessionRepository.findMyEndingSceneIds(visitorId, episodeIds));
        List<EndingReachCount> reaches = playSessionRepository.countEndingReaches(episodeIds);
        Map<Long, Integer> percents = reachedPercents(endings, reaches);
        long totalPlays = reaches.stream().mapToLong(EndingReachCount::reached).sum();

        List<EndingEntry> entries = endings.stream()
                .map(ending -> toEntry(ending, mine.contains(ending.getId()), percents.get(ending.getId())))
                .toList();
        int found = (int) entries.stream().filter(EndingEntry::found).count();
        return new EndingCollectionResponse(storyId, found, entries.size(), totalPlays, entries);
    }

    private EndingEntry toEntry(Scene ending, boolean found, int reachedPercent) {
        int episodeNo = ending.getEpisode().getEpisodeNo();
        if (!found) {
            return new EndingEntry(episodeNo, ending.getCode(), false, null, null, null,
                    ending.getEndingHint(), ending.isHiddenEnding(), reachedPercent);
        }
        return new EndingEntry(episodeNo, ending.getCode(), true, ending.getEndingTitle(),
                mediaUrlResolver.toUrl(ending.getMediaKey()), ending.getEndingResult(), null,
                ending.isHiddenEnding(), reachedPercent);
    }

    /** 회차마다 엔딩 비율의 합이 100이 되게 (아무도 끝내지 않은 회차는 모두 0) */
    private Map<Long, Integer> reachedPercents(List<Scene> endings, List<EndingReachCount> reaches) {
        Map<Long, Long> reachedByScene = new HashMap<>();
        reaches.forEach(r -> reachedByScene.put(r.endingSceneId(), r.reached()));

        Map<Long, List<Scene>> byEpisode = new LinkedHashMap<>();
        endings.forEach(e -> byEpisode.computeIfAbsent(e.getEpisode().getId(), k -> new ArrayList<>()).add(e));

        Map<Long, Integer> percents = new HashMap<>();
        byEpisode.values().forEach(scenes -> {
            List<Integer> values = Percentages.of(
                    scenes.stream().map(s -> reachedByScene.getOrDefault(s.getId(), 0L)).toList());
            for (int i = 0; i < scenes.size(); i++) {
                percents.put(scenes.get(i).getId(), values.get(i));
            }
        });
        return percents;
    }
}
