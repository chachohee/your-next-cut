package com.yournextcut.admin.audit;

import com.yournextcut.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 이력 보관 (api.md 4.0-4). 저장소는 올린 파일을 메모리에 담는 가짜 */
@IntegrationTest
class AuditLogArchiverTest {

    static final LocalDate NEW_YEAR_2027 = LocalDate.of(2027, 1, 2);

    @Autowired
    AuditLogArchiver archiver;

    @Autowired
    AdminAuditLogRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ObjectMapper objectMapper;

    /** key → 압축을 푼 줄들 */
    static class FakeStorage implements ArchiveStorage {
        final Map<String, List<String>> files = new LinkedHashMap<>();

        @Override
        public boolean isAvailable() {
            return true;
        }

        @Override
        public void upload(String key, Path file) {
            try (var in = new GZIPInputStream(new ByteArrayInputStream(Files.readAllBytes(file)))) {
                files.put(key, new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    void log(LocalDateTime at, String body) {
        repository.insert(null, "admin", true, "PATCH", "/api/admin/stories/1", 200, body, "203.0.113.7", at);
    }

    int countYear(int year) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM admin_audit_log WHERE YEAR(created_at) = ?", Integer.class, year);
    }

    @Test
    void 지난해보다_오래된_기록을_연도별_파일로_올리고_DB에서_지운다() {
        int before2026 = countYear(2026); // 다른 테스트가 커밋한 오늘(2026년) 기록이 있을 수 있음
        log(LocalDateTime.of(2024, 12, 31, 23, 59, 59), "{\"title\":\"새 제목\"}");
        log(LocalDateTime.of(2025, 1, 1, 0, 0), null);
        log(LocalDateTime.of(2025, 6, 1, 12, 0), null);
        log(LocalDateTime.of(2026, 1, 1, 0, 0), null); // 지난해(2026)는 DB에 남김
        FakeStorage storage = new FakeStorage();

        Map<Integer, Integer> archived = archiver.archive(NEW_YEAR_2027, storage);

        assertThat(archived).containsEntry(2024, 1).containsEntry(2025, 2).doesNotContainKey(2026);
        assertThat(storage.files).containsKeys("audit-logs/2024.jsonl.gz", "audit-logs/2025.jsonl.gz");
        assertThat(countYear(2024)).isZero();
        assertThat(countYear(2025)).isZero();
        assertThat(countYear(2026)).isEqualTo(before2026 + 1);

        JsonNode line = objectMapper.readTree(storage.files.get("audit-logs/2024.jsonl.gz").getFirst());
        assertThat(line.get("actor").asString()).isEqualTo("admin");
        assertThat(line.get("path").asString()).isEqualTo("/api/admin/stories/1");
        assertThat(line.get("requestBody").get("title").asString()).isEqualTo("새 제목"); // 문자열이 아니라 JSON 그대로
        assertThat(line.get("ip").asString()).isEqualTo("203.0.113.7");
        assertThat(line.get("createdAt").asString()).isEqualTo("2024-12-31T23:59:59");
    }

    @Test
    void 올리기가_실패하면_아무것도_지우지_않는다() {
        log(LocalDateTime.of(2025, 3, 1, 9, 0), null);
        ArchiveStorage broken = new FakeStorage() {
            @Override
            public void upload(String key, Path file) {
                throw new IllegalStateException("저장소 응답 없음");
            }
        };

        assertThatThrownBy(() -> archiver.archive(NEW_YEAR_2027, broken)).isInstanceOf(IllegalStateException.class);
        assertThat(countYear(2025)).isEqualTo(1);
    }

    @Test
    void 천_건이_넘어도_빠짐없이_한_파일에_담는다() {
        for (int i = 0; i < 1001; i++) {
            log(LocalDateTime.of(2025, 1, 1, 0, 0).plusMinutes(i), null);
        }
        FakeStorage storage = new FakeStorage();

        assertThat(archiver.archive(NEW_YEAR_2027, storage)).containsEntry(2025, 1001);
        List<String> lines = storage.files.get("audit-logs/2025.jsonl.gz");
        assertThat(lines).hasSize(1001);
        assertThat(lines.stream().map(l -> objectMapper.readTree(l).get("id").asLong()).distinct()).hasSize(1001);
        assertThat(countYear(2025)).isZero();
    }

    @Test
    void 옮길_게_없으면_아무것도_올리지_않는다() {
        log(LocalDateTime.of(2026, 5, 1, 0, 0), null);
        FakeStorage storage = new FakeStorage();

        assertThat(archiver.archive(NEW_YEAR_2027, storage)).doesNotContainKeys(2026);
        assertThat(storage.files).doesNotContainKey("audit-logs/2026.jsonl.gz");
    }
}
