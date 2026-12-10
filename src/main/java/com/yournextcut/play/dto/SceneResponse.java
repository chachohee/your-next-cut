package com.yournextcut.play.dto;

import com.yournextcut.story.EndingResult;
import com.yournextcut.story.MediaType;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 플레이 화면의 장면 (api.md 3.7).
 * choices가 비어 있고 ending이 null이면 자동 진행 장면 → 프론트가 advance 호출
 */
/** summary: 장면 요약. 장면 이미지의 대체 텍스트로 씀 (compliance.md 13) */
public record SceneResponse(
        Long id,
        String code,
        @Nullable String summary,
        @Nullable String mediaUrl,
        @Nullable MediaType mediaType,
        List<Line> dialogue,
        List<ChoiceOption> choices,
        @Nullable Ending ending) {

    /** 대사 한 줄. mediaUrl: 이 줄부터 바꿔 보여줄 그림 (null이면 앞 그림 그대로, 맨 앞이면 장면 그림) */
    public record Line(@Nullable String speaker, String text, @Nullable String mediaUrl) {
    }

    public record ChoiceOption(Long id, String key, String label) {
    }

    /**
     * endingNo / totalEndings: 회차의 엔딩 중 몇 번째인지(장면 코드 순서, 엔딩 도감과 같음) / 회차의 엔딩 수.
     * isNew: 이 방문자가 처음 본 엔딩인지, reachedPercent: 끝까지 플레이한 사람 중 이 엔딩에 도달한 비율
     */
    public record Ending(String code, int endingNo, int totalEndings, String title, @Nullable EndingResult result,
            boolean isNew, int reachedPercent) {
    }
}
