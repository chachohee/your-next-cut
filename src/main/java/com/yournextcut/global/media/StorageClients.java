package com.yournextcut.global.media;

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

    static S3Client client(StorageProperties properties) {
        var builder = S3Client.builder().region(Region.of(properties.region()));
        if (hasEndpoint(properties)) {
            builder.endpointOverride(URI.create(properties.endpoint()));
        }
        return builder.build();
    }

    private static boolean hasEndpoint(StorageProperties properties) {
        return properties.endpoint() != null && !properties.endpoint().isBlank();
    }
}
