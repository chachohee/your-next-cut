package com.yournextcut.play.dto;

import java.util.List;

/** 선택하기 (api.md 3.9): 선택 비율 + 내 경로 + 다음 장면 */
public record ChooseResponse(Result result, List<String> path, SceneResponse nextScene, Progress progress) {

    public record Result(long totalPicks, List<Option> options) {
    }

    public record Option(Long choiceId, String label, int percent, boolean mine) {
    }
}
