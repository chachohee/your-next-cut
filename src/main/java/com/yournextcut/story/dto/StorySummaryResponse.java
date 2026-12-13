package com.yournextcut.story.dto;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 홈의 작품 카드 (api.md 3.4). 선택·엔딩 수는 공개 회차를 모두 더한 값.
 * featured: 관리자가 고른 홈 대표(목록 맨 앞), isNew: 첫 회차 공개 7일 안, hot: 최근 7일 플레이한 사람 수 상위 2개(10명 이상)
 */
public record StorySummaryResponse(
        Long id,
        String title,
        String logline,
        @Nullable String thumbnailUrl,
        String primaryGenre,
        List<String> genres,
        long episodeCount,
        long choiceCount,
        long endingCount,
        boolean featured,
        boolean isNew,
        boolean hot) {
}
