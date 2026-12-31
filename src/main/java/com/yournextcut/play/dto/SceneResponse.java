package com.yournextcut.play.dto;

import com.yournextcut.story.AnswerType;
import com.yournextcut.story.EndingResult;
import com.yournextcut.story.LineEffect;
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
        @Nullable Ending ending,
        @Nullable Investigation investigation) {

    /**
     * 대사 한 줄. mediaUrl: 이 줄부터 바꿔 보여줄 그림 (null이면 앞 그림 그대로, 맨 앞이면 장면 그림).
     * audioUrl: 이 줄의 음성 (없으면 null). 소리는 사용자가 켤 때만 재생.
     * effect: 대사 카드 대신 보여줄 연출 (없으면 null)
     */
    public record Line(@Nullable String speaker, String text, @Nullable String mediaUrl, @Nullable String audioUrl,
                       @Nullable LineEffect effect) {
    }

    /**
     * 조사 장면 (investigation.md). 단서·자물쇠가 없는 장면은 investigation 자체가 null.
     * 자물쇠의 정답은 넣지 않음: 서버가 POST /sessions/{id}/unlock에서 비교
     */
    public record Investigation(List<HotspotView> hotspots, @Nullable LockView lock) {
    }

    /** no: 장면 안 순서(1부터). 단서 수첩(브라우저 저장)이 찾은 단서를 이 번호로 기억함 */
    public record HotspotView(int no, String label, double x, double y, double width, double height,
                              @Nullable String mediaUrl, @Nullable String text) {
    }

    public record LockView(String prompt, AnswerType answerType, int answerLength,
                           double x, double y, double width, double height, List<String> hints) {
    }

    public record ChoiceOption(Long id, String key, String label) {
    }

    /**
     * endingNo / totalEndings: 회차의 엔딩 중 몇 번째인지(장면 코드 순서, 엔딩 도감과 같음) / 회차의 엔딩 수.
     * isNew: 이 방문자가 처음 본 엔딩인지, reachedPercent: 끝까지 플레이한 사람 중 이 엔딩에 도달한 비율.
     * episodeEnd: 회차 결말(다음 화에 계속)인지. nextEpisode: 회차 결말이고 다음 화가 공개돼 있으면 그 회차 (P-22)
     */
    public record Ending(String code, int endingNo, int totalEndings, String title, @Nullable EndingResult result,
            boolean isNew, int reachedPercent, boolean episodeEnd, @Nullable NextEpisode nextEpisode) {
    }

    /** free: 무료 회차인지. pointPrice: 여는 데 드는 포인트(무료면 null). purchased: 내가 이미 연 유료 회차인지 */
    public record NextEpisode(Long id, int episodeNo, boolean free, @Nullable Integer pointPrice, boolean purchased) {
    }
}
