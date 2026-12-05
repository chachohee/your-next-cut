package com.yournextcut.event;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.TestcontainersConfiguration;
import com.yournextcut.visitor.Visitor;
import com.yournextcut.visitor.VisitorRepository;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class EventApiTest {

    static final String VISIT = """
            {"type": "VISIT", "utmSource": "instagram", "path": "/stories/2"}
            """;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    VisitorRepository visitorRepository;

    @Autowired
    EventLogRepository eventLogRepository;

    UUID visitorId;

    @BeforeEach
    void setUp() {
        visitorId = visitorRepository.save(Visitor.create(null, null, null, LocalDateTime.now())).getId();
    }

    @Test
    void 방문_이벤트를_기록한다() {
        assertThat(mvc.post().uri("/api/events")
                .header("X-Visitor-Id", visitorId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(VISIT))
                .hasStatus(HttpStatus.NO_CONTENT);

        EventLog event = eventLogRepository.findAll().getFirst();
        assertThat(event.getVisitorId()).isEqualTo(visitorId);
        assertThat(event.getEventType()).isEqualTo(EventType.VISIT);
        assertThat(event.getUtmSource()).isEqualTo("instagram");
        assertThat(event.getPayload()).containsEntry("path", "/stories/2");
    }

    @Test
    void 헤더가_없으면_401_VISITOR_NOT_FOUND() {
        assertVisitorNotFound(null);
    }

    @Test
    void 등록되지_않은_방문자면_401_VISITOR_NOT_FOUND() {
        assertVisitorNotFound(UUID.randomUUID().toString());
    }

    @Test
    void UUID_형식이_아니면_401_VISITOR_NOT_FOUND() {
        assertVisitorNotFound("not-a-uuid");
    }

    @Test
    void 프론트는_VISIT_외의_이벤트를_보낼_수_없다() {
        assertThat(mvc.post().uri("/api/events")
                .header("X-Visitor-Id", visitorId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\": \"ENDING\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("INVALID_REQUEST"));
        assertThat(eventLogRepository.count()).isZero();
    }

    private void assertVisitorNotFound(String header) {
        var request = mvc.post().uri("/api/events").contentType(MediaType.APPLICATION_JSON).content(VISIT);
        if (header != null) {
            request.header("X-Visitor-Id", header);
        }
        assertThat(request)
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("VISITOR_NOT_FOUND"));
        assertThat(eventLogRepository.count()).isZero();
    }
}
