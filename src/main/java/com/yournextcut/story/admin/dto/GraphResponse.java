package com.yournextcut.story.admin.dto;

import com.yournextcut.story.Choice;
import com.yournextcut.story.EndingResult;
import com.yournextcut.story.Episode;
import com.yournextcut.story.Hotspot;
import com.yournextcut.story.LineEffect;
import com.yournextcut.story.MediaType;
import com.yournextcut.story.PublishStatus;
import com.yournextcut.story.Scene;
import com.yournextcut.story.SceneLock;
import java.util.List;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/** 에디터 화면 전체 (api.md 4.1). 노드 좌표는 저장하지 않고 프론트가 자동 배치 */
public record GraphResponse(
        Long episodeId,
        Long storyId,
        String storyTitle,
        int episodeNo,
        String title,
        PublishStatus status,
        @Nullable Long startSceneId,
        List<SceneItem> scenes,
        List<ChoiceItem> choices) {

    public static GraphResponse of(Episode episode, List<Scene> scenes, List<Choice> choices,
                                   Function<String, String> mediaUrl) {
        return new GraphResponse(episode.getId(), episode.getStory().getId(), episode.getStory().getTitle(),
                episode.getEpisodeNo(), episode.getTitle(), episode.getStatus(),
                episode.getStartScene() == null ? null : episode.getStartScene().getId(),
                scenes.stream().map(s -> SceneItem.of(s, mediaUrl)).toList(),
                choices.stream().map(ChoiceItem::from).toList());
    }

    public record SceneItem(
            Long id,
            String code,
            @Nullable String summary,
            List<LineItem> dialogue,
            @Nullable String mediaKey,
            @Nullable String mediaUrl,
            @Nullable MediaType mediaType,
            @Nullable Long nextSceneId,
            boolean isEnding,
            @Nullable String endingTitle,
            @Nullable String endingHint,
            @Nullable EndingResult endingResult,
            boolean isHiddenEnding,
            boolean isEpisodeEnd,
            List<HotspotItem> hotspots,
            @Nullable SceneLock lock) {

        public static SceneItem of(Scene s, Function<String, String> mediaUrl) {
            List<LineItem> lines = s.getDialogue() == null ? List.of() : s.getDialogue().stream()
                    .map(l -> new LineItem(l.speaker(), l.text(), l.mediaKey(), mediaUrl.apply(l.mediaKey()),
                            l.audioKey(), mediaUrl.apply(l.audioKey()), l.effect()))
                    .toList();
            return new SceneItem(s.getId(), s.getCode(), s.getSummary(), lines, s.getMediaKey(),
                    mediaUrl.apply(s.getMediaKey()), s.getMediaType(),
                    s.getNextScene() == null ? null : s.getNextScene().getId(),
                    s.isEnding(), s.getEndingTitle(), s.getEndingHint(), s.getEndingResult(), s.isHiddenEnding(),
                    s.isEpisodeEnd(), hotspots(s.getHotspots(), mediaUrl), s.getSceneLock());
        }

        private static List<HotspotItem> hotspots(@Nullable List<Hotspot> hotspots, Function<String, String> mediaUrl) {
            return hotspots == null ? List.of() : hotspots.stream()
                    .map(h -> new HotspotItem(h.label(), h.x(), h.y(), h.width(), h.height(), h.mediaKey(),
                            mediaUrl.apply(h.mediaKey()), h.text()))
                    .toList();
        }
    }

    /** 조사 장면 단서 (에디터용, mediaUrl은 확대 그림 미리보기). 자물쇠는 정답까지 그대로 (관리자만 봄) */
    public record HotspotItem(String label, double x, double y, double width, double height,
                              @Nullable String mediaKey, @Nullable String mediaUrl, @Nullable String text) {
    }

    /** 대사 한 줄. mediaKey가 있으면 이 줄부터 그 그림, audioKey는 이 줄의 음성, effect는 연출 (URL은 에디터 미리보기용) */
    public record LineItem(@Nullable String speaker, String text, @Nullable String mediaKey, @Nullable String mediaUrl,
                           @Nullable String audioKey, @Nullable String audioUrl, @Nullable LineEffect effect) {
    }

    public record ChoiceItem(Long id, Long fromSceneId, Long toSceneId, String choiceKey, String label, int sortOrder) {

        public static ChoiceItem from(Choice c) {
            return new ChoiceItem(c.getId(), c.getFromScene().getId(), c.getToScene().getId(),
                    c.getChoiceKey(), c.getLabel(), c.getSortOrder());
        }
    }
}
