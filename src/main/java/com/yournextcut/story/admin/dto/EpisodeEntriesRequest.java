package com.yournextcut.story.admin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 다음 화 시작 장면 연결을 통째로 바꿈 (api.md 4.1-2). 앞 화 결말 하나에 시작 장면 하나 */
public record EpisodeEntriesRequest(@NotNull @Size(max = 50) List<@Valid @NotNull Entry> entries) {

    public record Entry(@NotNull Long prevEndSceneId, @NotNull Long startSceneId) {
    }
}
