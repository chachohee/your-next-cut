package com.yournextcut.library.dto;

import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

/**
 * 내 플레이 목록의 한 줄 = 회차 하나의 가장 최근 플레이 (api.md 3.17).
 * 진행 중이면 sessionId로 바로 이어 봄. 끝났으면 본 엔딩 제목. foundEndings는 이 회차에서 지금까지 본 엔딩 수
 */
public record PlayHistoryResponse(
        Long sessionId,
        Long storyId,
        String storyTitle,
        @Nullable String thumbnailUrl,
        String primaryGenre,
        Long episodeId,
        int episodeNo,
        String episodeTitle,
        boolean finished,
        @Nullable String endingTitle,
        int foundEndings,
        int endingCount,
        LocalDateTime lastPlayedAt) {
}
