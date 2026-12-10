package com.yournextcut.genre.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** code는 바꿀 수 없어 받지 않음 */
public record UpdateGenreRequest(
        @NotBlank @Size(max = 30) String name,
        @NotNull @PositiveOrZero Integer sortOrder) {
}
