package com.yournextcut.global.media;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.global.media.dto.UploadUrlRequest;
import com.yournextcut.global.media.dto.UploadUrlResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 업로드 URL 서명 (api.md 4.3). 서명은 저장소에 요청하지 않고 계산만 하므로 R2·S3 없이 확인.
 * 실제로 올라가는지는 배포 때 R2에 올려 확인
 */
class MediaUploadServiceTest {

    static final StorageProperties R2 = new StorageProperties(
            "ync-media", "https://example-account.r2.cloudflarestorage.com", "auto", 5_000_000, 50_000_000);

    // 테스트용 가짜 키 (기본 키 읽기 순서 중 Java 시스템 속성)
    @BeforeAll
    static void fakeKeys() {
        System.setProperty("aws.accessKeyId", "test-access-key");
        System.setProperty("aws.secretAccessKey", "test-secret-key");
    }

    @AfterAll
    static void clearKeys() {
        System.clearProperty("aws.accessKeyId");
        System.clearProperty("aws.secretAccessKey");
    }

    MediaUploadService service = new MediaUploadService(R2);

    @Test
    void 장면_이미지는_서버가_만든_key로_5분짜리_URL을_주고_형식과_크기를_서명에_넣는다() {
        UploadUrlResponse response = service.issue(new UploadUrlRequest(MediaPurpose.SCENE, "image/webp", 120_000));

        assertThat(response.mediaKey()).matches(MediaKeys.SCENE).endsWith(".webp");
        assertThat(response.expiresIn()).isEqualTo(300);
        assertThat(response.uploadUrl())
                .startsWith("https://ync-media.example-account.r2.cloudflarestorage.com/" + response.mediaKey() + "?")
                .contains("X-Amz-Expires=300")
                // 다른 형식이나 다른 크기로 올리면 서명이 맞지 않아 저장소가 거절
                .containsPattern("X-Amz-SignedHeaders=[^&]*content-length")
                .containsPattern("X-Amz-SignedHeaders=[^&]*content-type");
    }

    @Test
    void 같은_요청이어도_key는_매번_다르다() {
        var request = new UploadUrlRequest(MediaPurpose.SCENE, "image/png", 1000);
        assertThat(service.issue(request).mediaKey()).isNotEqualTo(service.issue(request).mediaKey());
    }

    @Test
    void 영상은_장면에만_표지는_covers_폴더의_이미지만() {
        assertThat(service.issue(new UploadUrlRequest(MediaPurpose.SCENE, "video/mp4", 30_000_000)).mediaKey())
                .matches(MediaKeys.SCENE).endsWith(".mp4");
        assertThat(service.issue(new UploadUrlRequest(MediaPurpose.COVER, "image/jpeg", 1000)).mediaKey())
                .matches(MediaKeys.COVER).endsWith(".jpg");
        assertThatThrownBy(() -> service.issue(new UploadUrlRequest(MediaPurpose.COVER, "video/mp4", 1000)))
                .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.MEDIA_TYPE_NOT_ALLOWED);
    }

    @Test
    void 음성은_장면에만_m4a_mp3로_받고_한도는_이미지와_같다() {
        for (String type : new String[]{"audio/mp4", "audio/x-m4a"}) {
            assertThat(service.issue(new UploadUrlRequest(MediaPurpose.SCENE, type, 300_000)).mediaKey())
                    .as(type).matches(MediaKeys.SCENE_AUDIO).endsWith(".m4a");
        }
        assertThat(service.issue(new UploadUrlRequest(MediaPurpose.SCENE, "audio/mpeg", 300_000)).mediaKey())
                .matches(MediaKeys.SCENE_AUDIO).endsWith(".mp3");
        assertThatThrownBy(() -> service.issue(new UploadUrlRequest(MediaPurpose.COVER, "audio/mp4", 1000)))
                .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.MEDIA_TYPE_NOT_ALLOWED);
        assertThatThrownBy(() -> service.issue(new UploadUrlRequest(MediaPurpose.SCENE, "audio/mp4", 5_000_001)))
                .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.MEDIA_TOO_LARGE);
    }

    @Test
    void 실행될_수_있는_형식은_받지_않는다() {
        for (String type : new String[]{"text/html", "image/svg+xml", "application/javascript", "image/gif"}) {
            assertThatThrownBy(() -> service.issue(new UploadUrlRequest(MediaPurpose.SCENE, type, 1000)))
                    .as(type)
                    .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.MEDIA_TYPE_NOT_ALLOWED);
        }
    }

    @Test
    void 이미지와_영상은_한도가_다르다() {
        assertThatThrownBy(() -> service.issue(new UploadUrlRequest(MediaPurpose.SCENE, "image/webp", 5_000_001)))
                .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.MEDIA_TOO_LARGE);
        assertThat(service.issue(new UploadUrlRequest(MediaPurpose.SCENE, "video/mp4", 50_000_000)).mediaKey()).isNotBlank();
        assertThatThrownBy(() -> service.issue(new UploadUrlRequest(MediaPurpose.SCENE, "video/mp4", 50_000_001)))
                .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.MEDIA_TOO_LARGE);
    }

    @Test
    void 버킷이_없으면_발급하지_않는다() {
        var local = new MediaUploadService(new StorageProperties("", "", "auto", 1, 1));
        assertThatThrownBy(() -> local.issue(new UploadUrlRequest(MediaPurpose.SCENE, "image/webp", 1)))
                .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.STORAGE_NOT_CONFIGURED);
    }
}
