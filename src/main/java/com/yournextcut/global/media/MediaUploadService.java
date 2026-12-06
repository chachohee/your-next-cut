package com.yournextcut.global.media;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.global.media.dto.UploadUrlRequest;
import com.yournextcut.global.media.dto.UploadUrlResponse;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

/**
 * 업로드 URL 발급 (api.md 4.3). 브라우저가 이 URL로 저장소에 직접 올려서 큰 파일이 API 서버를 거치지 않음.
 * 서명은 서버 안에서 계산만 하고 저장소에 요청을 보내지 않음
 */
@Service
public class MediaUploadService {

    static final Duration EXPIRES_IN = Duration.ofMinutes(5);

    /** 허용 형식 → 확장자. 확장자는 사용자가 보낸 파일 이름이 아니라 형식에서 정함 (security.md 12번) */
    private static final Map<String, String> IMAGE_TYPES = Map.of(
            "image/webp", "webp", "image/png", "png", "image/jpeg", "jpg");
    private static final Map<String, String> VIDEO_TYPES = Map.of("video/mp4", "mp4");

    private final StorageProperties properties;
    private final @Nullable S3Presigner presigner;

    public MediaUploadService(StorageProperties properties) {
        this.properties = properties;
        this.presigner = properties.isConfigured() ? createPresigner(properties) : null;
    }

    private static S3Presigner createPresigner(StorageProperties properties) {
        S3Presigner.Builder builder = S3Presigner.builder().region(Region.of(properties.region()));
        if (properties.endpoint() != null && !properties.endpoint().isBlank()) {
            builder.endpointOverride(URI.create(properties.endpoint()));
        }
        return builder.build(); // 키는 기본 방식(환경 변수, 2단계 EC2는 서버 역할)으로 읽음
    }

    public UploadUrlResponse issue(UploadUrlRequest request) {
        if (presigner == null) {
            throw new BusinessException(ErrorCode.STORAGE_NOT_CONFIGURED);
        }
        String extension = extensionOf(request.purpose(), request.contentType());
        long limit = "mp4".equals(extension) ? properties.maxVideoBytes() : properties.maxImageBytes();
        if (request.size() > limit) {
            throw new BusinessException(ErrorCode.MEDIA_TOO_LARGE);
        }
        String folder = request.purpose() == MediaPurpose.SCENE ? "scenes/" : "covers/";
        String key = folder + UUID.randomUUID() + "." + extension;

        // 형식과 크기를 서명에 넣음: 다른 형식이나 더 큰 파일로 올리면 저장소가 서명 불일치로 거절
        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .contentType(request.contentType())
                .contentLength(request.size())
                .build();
        var presigned = presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(EXPIRES_IN)
                .putObjectRequest(put)
                .build());
        return new UploadUrlResponse(presigned.url().toString(), key, EXPIRES_IN.toSeconds());
    }

    private static String extensionOf(MediaPurpose purpose, String contentType) {
        String extension = IMAGE_TYPES.get(contentType);
        if (extension == null && purpose == MediaPurpose.SCENE) {
            extension = VIDEO_TYPES.get(contentType);
        }
        if (extension == null) {
            throw new BusinessException(ErrorCode.MEDIA_TYPE_NOT_ALLOWED);
        }
        return extension;
    }
}
