package com.yournextcut.global.media;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** DB에는 S3 key만 저장하고, 응답할 때 CDN 주소를 붙임 → CDN 도메인이 바뀌어도 데이터는 그대로 */
@Component
public class MediaUrlResolver {

    private final String baseUrl;

    public MediaUrlResolver(@Value("${app.media.base-url}") String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public @Nullable String toUrl(@Nullable String mediaKey) {
        return mediaKey == null ? null : baseUrl + "/" + mediaKey;
    }
}
