package com.yournextcut.visitor;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.support.IntegrationTest;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@IntegrationTest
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
    void 로봇이_만든_방문자는_표시한다_User_Agent는_저장하지_않는다() throws Exception {
        UUID bot = issue("Mozilla/5.0 (compatible; AhrefsBot/7.0; +http://ahrefs.com/robot/)");
        UUID person = issue("Mozilla/5.0 (iPhone; CPU iPhone OS 18_7 like Mac OS X) AppleWebKit/605.1.15 "
                + "(KHTML, like Gecko) Version/26.0 Mobile/15E148 Safari/604.1");

        assertThat(visitorRepository.findById(bot).orElseThrow().isBot()).isTrue();
        assertThat(visitorRepository.findById(person).orElseThrow().isBot()).isFalse();
    }

    private UUID issue(String userAgent) throws Exception {
        MvcTestResult result = mvc.post().uri("/api/visitors").header("User-Agent", userAgent)
                .contentType(MediaType.APPLICATION_JSON).content("{}").exchange();
        assertThat(result).hasStatus(HttpStatus.CREATED);
        String body = result.getResponse().getContentAsString();
        return UUID.fromString(body.replaceAll(".*\"visitorId\":\"([^\"]+)\".*", "$1"));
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
