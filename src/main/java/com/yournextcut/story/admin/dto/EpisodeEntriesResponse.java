package com.yournextcut.story.admin.dto;

import com.yournextcut.story.Episode;
import com.yournextcut.story.PublishStatus;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 다음 화 시작 장면 연결 (api.md 4.1-2). 앞 화의 회차 결말마다 지금 연결된 시작 장면(없으면 null).
 * 1화는 앞 화가 없어 prevEpisode가 null, endings는 빈 목록
 */
public record EpisodeEntriesResponse(@Nullable PrevEpisode prevEpisode, List<EndingEntry> endings) {

    public record PrevEpisode(Long id, int episodeNo, String title, PublishStatus status) {

        public static PrevEpisode from(Episode episode) {
            return new PrevEpisode(episode.getId(), episode.getEpisodeNo(), episode.getTitle(), episode.getStatus());
        }
    }

    public record EndingEntry(Long sceneId, String code, @Nullable String title, @Nullable Long startSceneId) {
    }
}
