package com.yournextcut.admin.audit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/**
 * 관리자 수정 이력 보관 (api.md 4.0-4, Notion T-14): 1년에 한 번, 지난해보다 오래된 기록을 연도별 gzip 파일로
 * 저장소에 올리고 DB에서 지움 → DB에는 1~2년치. 저장소에서는 5년 뒤 자동 삭제(수명 주기 규칙, 배포 때 설정)
 *
 * <p>순서: 파일 만들기 → 올리기 → 성공하면 지우기. 올리기가 실패하면 아무것도 지우지 않음.
 * 지우기 전에 서버가 죽어도 다음 실행이 같은 key로 다시 올리고(덮어씀) 지우므로 기록이 사라지지 않음
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditLogArchiver {

    static final String PREFIX = "audit-logs/";
    private static final int PAGE = 1000;

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    /**
     * @param today 오늘 (2027-01-02면 2026-01-01보다 오래된 기록, 즉 2025년까지를 옮김)
     * @return 옮긴 연도별 기록 수
     */
    public Map<Integer, Integer> archive(LocalDate today, ArchiveStorage storage) {
        LocalDateTime cutoff = LocalDate.of(today.getYear() - 1, 1, 1).atStartOfDay();
        List<Integer> years = jdbc.queryForList("""
                SELECT DISTINCT YEAR(created_at) FROM admin_audit_log WHERE created_at < :cutoff ORDER BY 1
                """, Map.of("cutoff", Timestamp.valueOf(cutoff)), Integer.class);

        Map<Integer, Integer> archived = new LinkedHashMap<>();
        for (int year : years) {
            archived.put(year, archiveYear(year, storage));
        }
        return archived;
    }

    private int archiveYear(int year, ArchiveStorage storage) {
        var range = new MapSqlParameterSource()
                .addValue("from", Timestamp.valueOf(LocalDate.of(year, 1, 1).atStartOfDay()))
                .addValue("to", Timestamp.valueOf(LocalDate.of(year + 1, 1, 1).atStartOfDay()));
        Path file = null;
        try {
            file = Files.createTempFile("audit-" + year + "-", ".jsonl.gz");
            Written written = writeYear(file, range);
            storage.upload(PREFIX + year + ".jsonl.gz", file);
            // 파일에 쓴 기록까지만 지움 (그사이 들어온 기록은 없지만, 있어도 지우지 않게)
            int deleted = jdbc.update("""
                    DELETE FROM admin_audit_log WHERE created_at >= :from AND created_at < :to AND id <= :maxId
                    """, range.addValue("maxId", written.maxId()));
            log.info("관리자 수정 이력 {}년 {}건을 보관하고 DB에서 {}건 지움", year, written.count(), deleted);
            return written.count();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            if (file != null) {
                file.toFile().delete();
            }
        }
    }

    private record Written(int count, long maxId) {
    }

    /** 한 줄에 기록 하나(JSON Lines). id 순서로 1000건씩 읽어 메모리를 적게 씀 */
    private Written writeYear(Path file, MapSqlParameterSource range) throws IOException {
        int count = 0;
        long lastId = 0;
        try (var out = new BufferedWriter(new OutputStreamWriter(
                new GZIPOutputStream(Files.newOutputStream(file)), StandardCharsets.UTF_8))) {
            while (true) {
                List<Map<String, Object>> rows = jdbc.queryForList("""
                        SELECT id, admin_id, actor_username, root, method, path, status, request_body, ip, created_at
                        FROM admin_audit_log
                        WHERE created_at >= :from AND created_at < :to AND id > :afterId
                        ORDER BY id LIMIT :limit
                        """, range.addValue("afterId", lastId).addValue("limit", PAGE));
                for (Map<String, Object> row : rows) {
                    out.write(objectMapper.writeValueAsString(toJson(row)));
                    out.newLine();
                    lastId = ((Number) row.get("id")).longValue();
                    count++;
                }
                if (rows.size() < PAGE) {
                    return new Written(count, lastId);
                }
            }
        }
    }

    private Map<String, Object> toJson(Map<String, Object> row) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", row.get("id"));
        json.put("adminId", row.get("admin_id"));
        json.put("actor", row.get("actor_username"));
        json.put("root", row.get("root"));
        json.put("method", row.get("method"));
        json.put("path", row.get("path"));
        json.put("status", row.get("status"));
        Object body = row.get("request_body");
        json.put("requestBody", body == null ? null : objectMapper.readTree(body.toString()));
        json.put("ip", row.get("ip"));
        json.put("createdAt", row.get("created_at").toString()); // 드라이버가 LocalDateTime으로 줌 → 2026-01-01T00:00
        return json;
    }
}
