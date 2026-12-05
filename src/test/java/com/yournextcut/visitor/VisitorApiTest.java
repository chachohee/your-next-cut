package com.yournextcut.visitor;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.TestcontainersConfiguration;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class VisitorApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    VisitorRepository visitorRepository;

    @Test
    void 방문자를_발급하고_첫_유입_경로를_저장한다() throws Exception {
        MvcTestResult result = mvc.post().uri("/api/visitors")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"utmSource": "instagram", "utmMedium": "reels", "utmCampaign": "mystery01_teaser"}
                        """)
                .exchange();

        assertThat(result).hasStatus(HttpStatus.CREATED);
        String body = result.getResponse().getContentAsString();
        UUID visitorId = UUID.fromString(body.replaceAll(".*\"visitorId\":\"([^\"]+)\".*", "$1"));

        Visitor saved = visitorRepository.findById(visitorId).orElseThrow();
        assertThat(saved.getFirstUtmSource()).isEqualTo("instagram");
        assertThat(saved.getFirstUtmMedium()).isEqualTo("reels");
        assertThat(saved.getFirstUtmCampaign()).isEqualTo("mystery01_teaser");
        assertThat(saved.getFirstSeenAt()).isNotNull();
    }

    @Test
    void 직접_접속이면_UTM_없이_발급한다() {
        assertThat(mvc.post().uri("/api/visitors").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.visitorId", v -> assertThat(v).asString().hasSize(36));
    }

    @Test
    void UTM이_너무_길면_400() {
        String longValue = "a".repeat(101);
        assertThat(mvc.post().uri("/api/visitors")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"utmSource\": \"" + longValue + "\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("INVALID_REQUEST"));
    }

    @Test
    void 새_방문자는_save할_때_merge가_아니라_persist된다() {
        Visitor visitor = Visitor.create(null, null, null, LocalDateTime.now());
        assertThat(visitor.isNew()).isTrue();

        // merge였다면 다른 인스턴스(복사본)가 돌아옴. persist면 같은 인스턴스
        Visitor saved = visitorRepository.save(visitor);

        assertThat(saved).isSameAs(visitor);

        // id를 직접 넣는 엔티티는 INSERT가 flush 때 나가고, @PostPersist도 그때 호출됨
        visitorRepository.flush();
        assertThat(saved.isNew()).isFalse();
    }
}
