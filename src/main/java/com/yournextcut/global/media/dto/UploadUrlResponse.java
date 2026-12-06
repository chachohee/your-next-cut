package com.yournextcut.global.media.dto;

/**
 * @param uploadUrl 이 주소로 PUT (요청의 Content-Type 그대로)
 * @param mediaKey  올린 뒤 장면·작품 저장 때 보낼 값
 */
public record UploadUrlResponse(String uploadUrl, String mediaKey, long expiresIn) {
}
