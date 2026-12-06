package com.yournextcut.global.config;

import com.yournextcut.TestcontainersConfiguration;
import com.yournextcut.admin.AdminLoginGuard;
import com.yournextcut.support.AdminTestAccount;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 운영 설정(application-prod.yml)의 forward-headers-strategy=native가 실제 Tomcat에서 동작하는지.
 * MockMvc는 Tomcat을 거치지 않아 확인할 수 없어서 서버를 실제로 띄움 (컨텍스트가 하나 더 생겨 느림)
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.stat.scheduler.enabled=false",
        "app.admin.username=" + AdminTestAccount.USERNAME,
        "app.admin.password-hash=" + AdminTestAccount.PASSWORD_HASH,
        "server.forward-headers-strategy=native",
        "server.servlet.session.cookie.secure=false"
})
@Import(TestcontainersConfiguration.class)
class ForwardedIpTest {

    static final String ACTOR = "forwarded-ip-check";

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AdminLoginGuard loginGuard;

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM admin_audit_log WHERE actor_username = ?", ACTOR);
        loginGuard.reset();
    }

    @Test
    void 내부_네트워크의_앞단이_보낸_X_Forwarded_For를_관리자_이력의_IP로_남긴다() {
        RestClient client = RestClient.create("http://localhost:" + port);
        var csrf = client.get().uri("/api/admin/csrf").retrieve().toEntity(JsonNode.class);
        String session = csrf.getHeaders().getFirst(HttpHeaders.SET_COOKIE).split(";")[0];

        // 테스트는 127.0.0.1에서 보냄 → Tomcat이 믿는 내부 주소라 헤더 값을 접속 주소로 씀
        var status = client.post().uri("/api/admin/login")
                .header(HttpHeaders.COOKIE, session)
                .header(csrf.getBody().get("headerName").asString(), csrf.getBody().get("token").asString())
                .header("X-Forwarded-For", "203.0.113.7")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", ACTOR, "password", "wrong-password"))
                .exchange((request, response) -> response.getStatusCode().value());

        assertThat(status).isEqualTo(401);
        assertThat(jdbc.queryForObject("SELECT ip FROM admin_audit_log WHERE actor_username = ?", String.class, ACTOR))
                .isEqualTo("203.0.113.7");
    }
}
