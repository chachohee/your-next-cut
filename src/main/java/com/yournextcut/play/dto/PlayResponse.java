package com.yournextcut.play.dto;

/** 플레이 시작·세션 조회·자동 진행의 응답 (api.md 3.7, 3.8) */
public record PlayResponse(Long sessionId, PlayEpisode episode, SceneResponse scene, Progress progress) {
}
