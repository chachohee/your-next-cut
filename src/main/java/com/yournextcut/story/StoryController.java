package com.yournextcut.story;

import com.yournextcut.story.dto.StoryDetailResponse;
import com.yournextcut.story.dto.StorySummaryResponse;
import com.yournextcut.visitor.CurrentVisitor;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class StoryController {

    private final StoryQueryService storyQueryService;

    /** genre를 빼면 전체. 없는 장르 코드면 빈 목록 */
    @GetMapping("/api/stories")
    public List<StorySummaryResponse> list(@RequestParam(required = false) @Nullable String genre) {
        return storyQueryService.findStories(genre, LocalDateTime.now());
    }

    /** 방문자 헤더가 있으면 내가 본 엔딩 수를 같이 내림 */
    @GetMapping("/api/stories/{storyId}")
    public StoryDetailResponse detail(@PathVariable Long storyId,
            @CurrentVisitor(required = false) @Nullable UUID visitorId) {
        return storyQueryService.findStory(storyId, visitorId);
    }
}
