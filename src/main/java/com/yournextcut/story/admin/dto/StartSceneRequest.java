package com.yournextcut.story.admin.dto;

import jakarta.validation.constraints.NotNull;

public record StartSceneRequest(@NotNull Long sceneId) {
}
