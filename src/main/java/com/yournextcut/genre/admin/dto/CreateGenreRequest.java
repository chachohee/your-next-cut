package com.yournextcut.genre.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateGenreRequest(
        @NotNull @Pattern(regexp = "[A-Z][A-Z_]{1,29}", message = "영문 대문자와 _로 2~30자") String code,
        @NotBlank @Size(max = 30) String name,
        @NotNull @PositiveOrZero Integer sortOrder) {
}
