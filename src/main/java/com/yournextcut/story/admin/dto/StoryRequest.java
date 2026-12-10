package com.yournextcut.story.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.yournextcut.global.media.MediaKeys;
import jakarta.validation.constraints.Pattern;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * 작품 생성·수정 공통. 수정도 화면의 값을 통째로 보냄 (필드가 4개라 부분 수정보다 단순)
 * genreCodes에 대표 장르가 없어도 서버가 넣음
 */
public record StoryRequest(
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 255) String logline,
        @NotBlank String primaryGenreCode,
        @NotNull @Size(max = 10) Set<@NotBlank String> genreCodes,
        @Nullable @Pattern(regexp = MediaKeys.COVER, message = "covers/이름.webp|png|jpg 형식") String coverKey) {
}
