package com.yournextcut.story;

import org.jspecify.annotations.Nullable;

/** 대사 한 줄. speaker가 null이면 지문(나레이션) */
public record DialogueLine(@Nullable String speaker, String text) {
}
