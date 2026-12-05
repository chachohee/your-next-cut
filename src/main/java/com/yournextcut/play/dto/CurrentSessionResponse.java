package com.yournextcut.play.dto;

/** 이어보기 (api.md 3.6) */
public record CurrentSessionResponse(Long sessionId, String currentSceneCode, long choicesMade) {
}
