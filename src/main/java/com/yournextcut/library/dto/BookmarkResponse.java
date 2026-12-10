package com.yournextcut.library.dto;

import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

/** 보관함의 작품 한 개 (api.md 3.16). primaryGenre는 장르 코드(홈 카드와 같음) */
public record BookmarkResponse(
        Long storyId,
        String title,
        String logline,
        @Nullable String thumbnailUrl,
        String primaryGenre,
        LocalDateTime bookmarkedAt) {
}
