package com.yournextcut.global.media;

import com.yournextcut.admin.audit.ArchiveStorage;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.nio.file.Path;

/** 수정 이력 보관 파일을 저장소(1단계 R2, 2단계 S3)에 올림. 저장소가 설정되지 않은 서버에서는 만들어지지 않음 */
@Component
class S3ArchiveStorage implements ArchiveStorage {

    private final StorageProperties properties;
    private final S3Client client;

    S3ArchiveStorage(StorageProperties properties) {
        this.properties = properties;
        this.client = properties.isConfigured() ? StorageClients.client(properties) : null;
    }

    @Override
    public boolean isAvailable() {
        return client != null;
    }

    @Override
    public void upload(String key, Path file) {
        if (client == null) {
            throw new IllegalStateException("파일 저장소가 설정되지 않았습니다.");
        }
        client.putObject(PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .contentType("application/gzip")
                .build(), RequestBody.fromFile(file));
    }
}
