package com.yournextcut.play.dto;

import jakarta.validation.constraints.NotNull;

/** 고른 선택지 id만 받음. 다음 장면·결과는 서버가 DB 기준으로 정함 */
public record ChooseRequest(@NotNull Long choiceId) {
}
