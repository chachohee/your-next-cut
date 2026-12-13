package com.yournextcut.play.dto;

/** 작품별 플레이한 사람 수 (HOT 표시) */
public record StoryPlayerCount(Long storyId, long players) {
}
