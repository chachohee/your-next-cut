package com.yournextcut.play.dto;

import com.yournextcut.story.Episode;
import com.yournextcut.story.Story;

/**
 * 플레이 중인 회차의 작품 정보. 새로고침·이어보기로 플레이 화면에 바로 들어와도
 * 테마 색(대표 장르), 나가기 링크(작품), 상단 표시(제목·회차), 처음부터 다시(회차)를 알 수 있게
 */
public record PlayEpisode(Long episodeId, int episodeNo, Long storyId, String storyTitle, String primaryGenre) {

    public static PlayEpisode from(Episode episode) {
        Story story = episode.getStory();
        return new PlayEpisode(episode.getId(), episode.getEpisodeNo(), story.getId(), story.getTitle(),
                story.getPrimaryGenre().getCode());
    }
}
