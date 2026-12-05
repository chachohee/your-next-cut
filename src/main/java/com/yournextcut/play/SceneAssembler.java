package com.yournextcut.play;

import com.yournextcut.global.media.MediaUrlResolver;
import com.yournextcut.play.dto.SceneResponse;
import com.yournextcut.play.dto.SceneResponse.ChoiceOption;
import com.yournextcut.play.dto.SceneResponse.Ending;
import com.yournextcut.stat.Percentages;
import com.yournextcut.story.ChoiceRepository;
import com.yournextcut.story.Scene;
import com.yournextcut.story.SceneRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 장면 응답 조립. 선택지(일반 장면) 또는 엔딩 정보(엔딩 장면)를 붙임 */
@Component
@RequiredArgsConstructor
class SceneAssembler {

    private final ChoiceRepository choiceRepository;
    private final PlaySessionRepository playSessionRepository;
    private final SceneRepository sceneRepository;
    private final MediaUrlResolver mediaUrlResolver;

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
                scene.getDialogue() == null ? List.of() : scene.getDialogue(),
                choices,
                scene.isEnding() ? ending(session, scene) : null);
    }

    private Ending ending(PlaySession session, Scene scene) {
        Long episodeId = session.getEpisode().getId();
        boolean seenBefore = playSessionRepository.existsByVisitorIdAndEndingSceneIdAndIdLessThan(
                session.getVisitor().getId(), scene.getId(), session.getId());
        // 엔딩 분포는 집계 테이블 없이 play_session을 바로 셈 (ERD 설계 메모)
        int reachedPercent = Percentages.of(
                playSessionRepository.countByEpisodeIdAndEndingSceneId(episodeId, scene.getId()),
                playSessionRepository.countByEpisodeIdAndEndingSceneIsNotNull(episodeId));
        int endingNo = (int) sceneRepository.countEndingsBefore(episodeId, scene.getCode()) + 1;
        return new Ending(scene.getCode(), endingNo, session.getEpisode().getEndingCount(), scene.getEndingTitle(),
                scene.getEndingResult(), !seenBefore, reachedPercent);
    }
}
