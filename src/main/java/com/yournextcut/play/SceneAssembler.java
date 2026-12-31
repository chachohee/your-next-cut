package com.yournextcut.play;

import com.yournextcut.global.media.MediaUrlResolver;
import com.yournextcut.play.dto.SceneResponse;
import com.yournextcut.play.dto.SceneResponse.ChoiceOption;
import com.yournextcut.play.dto.SceneResponse.Ending;
import com.yournextcut.play.dto.SceneResponse.HotspotView;
import com.yournextcut.play.dto.SceneResponse.Investigation;
import com.yournextcut.play.dto.SceneResponse.LockView;
import com.yournextcut.play.dto.SceneResponse.NextEpisode;
import com.yournextcut.play.dto.SceneResponse.Line;
import com.yournextcut.purchase.PurchaseQuery;
import com.yournextcut.stat.EndingStatQuery;
import com.yournextcut.stat.Percentages;
import com.yournextcut.story.ChoiceRepository;
import com.yournextcut.story.Episode;
import com.yournextcut.story.EpisodeRepository;
import com.yournextcut.story.Hotspot;
import com.yournextcut.story.PublishStatus;
import com.yournextcut.story.Scene;
import com.yournextcut.story.SceneLock;
import com.yournextcut.story.SceneRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 장면 응답 조립. 선택지(일반 장면) 또는 엔딩 정보(엔딩 장면)를 붙임 */
@Component
@RequiredArgsConstructor
class SceneAssembler {

    private final ChoiceRepository choiceRepository;
    private final PlaySessionRepository playSessionRepository;
    private final SceneRepository sceneRepository;
    private final EpisodeRepository episodeRepository;
    private final MediaUrlResolver mediaUrlResolver;
    private final EndingStatQuery endingStatQuery;
    private final PurchaseQuery purchaseQuery;

    SceneResponse toResponse(PlaySession session, Scene scene) {
        List<ChoiceOption> choices = scene.isEnding()
                ? List.of()
                : choiceRepository.findByFromSceneIdOrderBySortOrder(scene.getId()).stream()
                        .map(c -> new ChoiceOption(c.getId(), c.getChoiceKey(), c.getLabel()))
                        .toList();
        return new SceneResponse(
                scene.getId(),
                scene.getCode(),
                scene.getSummary(),
                mediaUrlResolver.toUrl(scene.getMediaKey()),
                scene.getMediaType(),
                scene.getDialogue() == null ? List.of() : scene.getDialogue().stream()
                        .map(l -> new Line(l.speaker(), l.text(), mediaUrlResolver.toUrl(l.mediaKey()),
                                mediaUrlResolver.toUrl(l.audioKey()), l.effect()))
                        .toList(),
                choices,
                scene.isEnding() ? ending(session, scene) : null,
                investigation(scene));
    }

    /** 정답(answer)은 옮기지 않음 → 응답 JSON에 나갈 수 없음 */
    private @Nullable Investigation investigation(Scene scene) {
        List<Hotspot> hotspots = scene.getHotspots() == null ? List.of() : scene.getHotspots();
        SceneLock lock = scene.getSceneLock();
        if (hotspots.isEmpty() && lock == null) {
            return null;
        }
        List<HotspotView> views = IntStream.range(0, hotspots.size())
                .mapToObj(i -> {
                    Hotspot h = hotspots.get(i);
                    return new HotspotView(i + 1, h.label(), h.x(), h.y(), h.width(), h.height(),
                            mediaUrlResolver.toUrl(h.mediaKey()), h.text());
                })
                .toList();
        LockView lockView = lock == null ? null : new LockView(lock.prompt(), lock.answerType(), lock.answerLength(),
                lock.x(), lock.y(), lock.width(), lock.height(), lock.hints());
        return new Investigation(views, lockView);
    }

    private Ending ending(PlaySession session, Scene scene) {
        Long episodeId = session.getEpisode().getId();
        boolean seenBefore = playSessionRepository.existsByVisitorIdAndEndingSceneIdAndIdLessThan(
                session.getVisitor().getId(), scene.getId(), session.getId());
        int reachedPercent = reachedPercent(session, episodeId, scene.getId());
        int endingNo = (int) sceneRepository.countEndingsBefore(episodeId, scene.getCode()) + 1;
        return new Ending(scene.getCode(), endingNo, session.getEpisode().getEndingCount(), scene.getEndingTitle(),
                scene.getEndingResult(), !seenBefore, reachedPercent, scene.isEpisodeEnd(), nextEpisode(session, scene));
    }

    /** 회차 결말일 때만 다음 화를 찾음 (최종 엔딩은 쿼리 없음). 다음 화가 아직 공개 전이면 null → "다음 화 준비 중" */
    private @Nullable NextEpisode nextEpisode(PlaySession session, Scene scene) {
        if (!scene.isEpisodeEnd()) {
            return null;
        }
        Episode episode = session.getEpisode();
        return episodeRepository.findByStoryIdAndEpisodeNo(episode.getStory().getId(), episode.getEpisodeNo() + 1)
                .filter(next -> next.getStatus() == PublishStatus.PUBLISHED)
                .map(next -> new NextEpisode(next.getId(), next.getEpisodeNo(), next.isFree(),
                        next.getPointPrice(),
                        !next.isFree() && purchaseQuery.isPurchased(session.getVisitor().getId(), next.getId())))
                .orElse(null);
    }

    /**
     * 엔딩 분포는 1분마다 다시 세는 ending_stat에서 읽음 (요청마다 회차의 세션을 전부 세지 않게).
     * 방금 끝난 내 세션은 아직 집계 전이라 1건을 더함 → 첫 플레이어도 0%가 아니라 100% (선택 비율과 같은 방식).
     * 마지막 집계보다 늦게 끝났으면 집계 전으로 봄. 집계와 같은 순간에 끝나면 몇 초 동안 1건 차이가 날 수 있음
     */
    private int reachedPercent(PlaySession session, Long episodeId, Long endingSceneId) {
        Map<Long, Long> counts = endingStatQuery.reachCounts(List.of(episodeId));
        long mine = session.getFinishedAt() != null && session.getFinishedAt().isAfter(endingStatQuery.lastRecountAt()) ? 1 : 0;
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        return Percentages.of(counts.getOrDefault(endingSceneId, 0L) + mine, total + mine);
    }
}
