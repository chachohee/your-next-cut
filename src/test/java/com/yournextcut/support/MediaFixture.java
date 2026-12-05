package com.yournextcut.support;

import com.yournextcut.story.MediaType;
import com.yournextcut.story.Scene;
import jakarta.persistence.EntityManager;
import java.util.List;

/** 공개 검증(MEDIA_PRESENT)을 통과하도록 장면에 미디어를 넣음 */
public final class MediaFixture {

    private MediaFixture() {
    }

    public static void fill(EntityManager em, PlayFixture f) {
        for (Scene scene : List.of(f.s1, f.s2a, f.s2b, f.s3, f.e1, f.e2)) {
            scene.changeMedia("scenes/" + scene.getCode().toLowerCase() + ".webp", MediaType.IMAGE);
        }
        em.flush();
    }
}
