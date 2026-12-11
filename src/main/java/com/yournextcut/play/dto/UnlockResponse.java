package com.yournextcut.play.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/**
 * 자물쇠 풀기 (api.md 3.9-2). 맞으면 다음 장면(PlayResponse와 같은 필드), 틀리면 {"correct": false}만.
 * 오답은 요청 오류가 아니라 게임 결과라 200으로 보냄
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UnlockResponse(boolean correct, @Nullable Long sessionId, @Nullable PlayEpisode episode,
                             @Nullable SceneResponse scene, @Nullable Progress progress) {

    public static UnlockResponse wrong() {
        return new UnlockResponse(false, null, null, null, null);
    }

    public static UnlockResponse opened(PlayResponse next) {
        return new UnlockResponse(true, next.sessionId(), next.episode(), next.scene(), next.progress());
    }
}
