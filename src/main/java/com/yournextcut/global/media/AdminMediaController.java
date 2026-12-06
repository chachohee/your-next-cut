package com.yournextcut.global.media;

import com.yournextcut.global.media.dto.UploadUrlRequest;
import com.yournextcut.global.media.dto.UploadUrlResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 작품 편집 권한이 있어야 함 (SecurityConfig: /api/admin/media/** → STORY_EDIT) */
@RestController
@RequiredArgsConstructor
public class AdminMediaController {

    private final MediaUploadService mediaUploadService;

    @PostMapping("/api/admin/media/presigned-url")
    public UploadUrlResponse uploadUrl(@Valid @RequestBody UploadUrlRequest request) {
        return mediaUploadService.issue(request);
    }
}
