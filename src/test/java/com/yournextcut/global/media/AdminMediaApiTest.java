package com.yournextcut.global.media;

import com.yournextcut.admin.AdminPermission;
import com.yournextcut.admin.account.AdminAccount;
import com.yournextcut.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.util.List;

import static com.yournextcut.support.AdminRequests.account;
import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;

/** 테스트 설정에는 버킷이 없음(로컬 개발과 같음). 서명 자체는 MediaUploadServiceTest */
@IntegrationTest
class AdminMediaApiTest {

    static final String BODY = """
            {"purpose": "SCENE", "contentType": "image/webp", "size": 1000}""";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Test
    void 저장소가_없으면_503으로_알려준다() {
        assertThat(mvc.post().uri("/api/admin/media/presigned-url").with(admin())
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .bodyJson().extractingPath("$.code").isEqualTo("STORAGE_NOT_CONFIGURED");
    }

    @Test
    void 용도와_크기가_없으면_400() {
        assertThat(mvc.post().uri("/api/admin/media/presigned-url").with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"contentType": "image/webp", "size": 0}"""))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST");
    }

    @Test
    void 작품_편집_권한이_없으면_403() {
        AdminAccount viewer = new AdminAccount("viewer", "{noop}x", List.of(AdminPermission.GENRE_MANAGE));
        viewer.changePassword("{noop}y");
        em.persist(viewer);
        em.flush();

        assertThat(mvc.post().uri("/api/admin/media/presigned-url")
                .with(account(viewer.getId(), viewer.getUsername(), viewer.getSessionVersion()))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson().extractingPath("$.code").isEqualTo("ACCESS_DENIED");
    }
}
