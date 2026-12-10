package com.yournextcut.global.media;

import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

/** 저장소 접속 설정을 한 곳에서. R2는 엔드포인트를 지정하고 S3는 비움 (Notion T-15) */
final class StorageClients {

    private StorageClients() {
    }

    static S3Presigner presigner(StorageProperties properties) {
        S3Presigner.Builder builder = S3Presigner.builder().region(Region.of(properties.region()));
        if (hasEndpoint(properties)) {
            builder.endpointOverride(URI.create(properties.endpoint()));
        }
        return builder.build(); // 키는 기본 방식(환경 변수, 2단계 EC2는 서버 역할)으로 읽음
    }

    /**
     * SDK 2.30부터 업로드마다 CRC32 체크섬을 기본으로 붙이는데, R2가 이를 지원하지 않아 오류가 난다는 Cloudflare 공지가 있음
     * → 필요한 요청에만 붙임. S3에서도 그대로 동작함 (실제 R2 동작은 배포 때 확인)
     */
    static S3Client client(StorageProperties properties) {
        var builder = S3Client.builder()
                .region(Region.of(properties.region()))
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED);
        if (hasEndpoint(properties)) {
            builder.endpointOverride(URI.create(properties.endpoint()));
        }
        return builder.build();
    }

    private static boolean hasEndpoint(StorageProperties properties) {
        return properties.endpoint() != null && !properties.endpoint().isBlank();
    }
}
