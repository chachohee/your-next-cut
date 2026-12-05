package com.yournextcut.story.dto;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** 홈의 작품 카드 (api.md 3.4). 선택·엔딩 수는 공개 회차를 모두 더한 값 */
public record StorySummaryResponse(
        Long id,
        String title,
        String logline,
        @Nullable String thumbnailUrl,
        String primaryGenre,
        List<String> genres,
        long episodeCount,
        long choiceCount,
        long endingCount) {
}
