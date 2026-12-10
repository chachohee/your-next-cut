package com.yournextcut.global.media;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 파일 저장소 (S3 API). 1단계 Cloudflare R2, 2단계 AWS S3 — 코드는 같고 이 값만 바뀜 (architecture.md, Notion T-15).
 * 키는 환경 변수(AWS_ACCESS_KEY_ID, AWS_SECRET_ACCESS_KEY)로만 주입하고 여기에 두지 않음
 *
 * @param bucket        비어 있으면 업로드 불가 (로컬 개발)
 * @param endpoint      R2: https://(계정 id).r2.cloudflarestorage.com, S3는 비움(리전 기본 주소)
 * @param region        R2는 auto, S3는 ap-northeast-2
 * @param maxImageBytes 이미지 한도. 처음 값이라 실제 컷 크기를 보고 조정
 * @param maxVideoBytes 영상 한도
 */
@ConfigurationProperties("app.storage")
public record StorageProperties(
        @Nullable String bucket,
        @Nullable String endpoint,
        String region,
        long maxImageBytes,
        long maxVideoBytes) {

    public boolean isConfigured() {
        return bucket != null && !bucket.isBlank();
    }
}
