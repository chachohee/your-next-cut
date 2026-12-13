package com.yournextcut.global.media;

import com.yournextcut.story.MediaType;
import org.jspecify.annotations.Nullable;

/**
 * 미디어 key 형식. 업로드 URL 발급(api.md 4.3)도 이 형식으로 key를 만듦.
 * 사용자가 보낸 파일 이름을 경로로 쓰지 않고, 정해진 폴더·이름 문자·확장자만 허용 (security.md 12번)
 */
public final class MediaKeys {

    /** 장면 이미지·영상: scenes/7c1e…webp */
    public static final String SCENE = "scenes/[a-z0-9][a-z0-9-]{0,63}\\.(webp|png|jpg|mp4)";

    /** 대사 줄마다 바꾸는 그림(이미지만): 장면 이미지와 같은 폴더 */
    public static final String SCENE_IMAGE = "scenes/[a-z0-9][a-z0-9-]{0,63}\\.(webp|png|jpg)";

    /** 대사 줄 음성: 장면 이미지와 같은 폴더 (2026-12-13) */
    public static final String SCENE_AUDIO = "scenes/[a-z0-9][a-z0-9-]{0,63}\\.(m4a|mp3)";

    /** 작품 표지(이미지만): covers/7c1e…webp */
    public static final String COVER = "covers/[a-z0-9][a-z0-9-]{0,63}\\.(webp|png|jpg)";

    private MediaKeys() {
    }

    public static @Nullable MediaType typeOf(@Nullable String key) {
        if (key == null) {
            return null;
        }
        return key.endsWith(".mp4") ? MediaType.VIDEO : MediaType.IMAGE;
    }
}
