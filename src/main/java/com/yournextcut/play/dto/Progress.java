package com.yournextcut.play.dto;

/** 상단 진행도: 고른 횟수 / 플레이어당 선택 횟수 */
public record Progress(long choicesMade, int totalChoices) {
}
