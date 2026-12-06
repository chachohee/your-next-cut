package com.yournextcut.global.media.dto;

import com.yournextcut.global.media.MediaPurpose;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 파일 이름은 받지 않음: key는 서버가 만듦 (security.md 12번)
 *
 * @param size 바이트. 서명에 넣어서 이 크기 그대로만 올라감
 */
public record UploadUrlRequest(@NotNull MediaPurpose purpose, @NotBlank String contentType, @Positive long size) {
}
