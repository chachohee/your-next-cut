package com.yournextcut.admin.audit;

import com.yournextcut.admin.audit.dto.AuditLogEntry;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

/**
 * 수정 이력은 추가만 하고 고치지 않는 기록이라 엔티티 없이 SQL로 (choice_log와 같은 성격).
 * 조회는 id 기준 키셋 페이지: OFFSET 없이 "이 id보다 작은 것"으로 다음 페이지를 읽음
 */
@Repository
@RequiredArgsConstructor
public class AdminAuditLogRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public void insert(@Nullable Long adminId, String actorUsername, boolean root, String method, String path,
                       int status, @Nullable String requestBodyJson, @Nullable String ip, LocalDateTime createdAt) {
        jdbc.update("""
                INSERT INTO admin_audit_log
                    (admin_id, actor_username, root, method, path, status, request_body, ip, created_at)
                VALUES (:adminId, :actor, :root, :method, :path, :status, :body, :ip, :createdAt)
                """, new MapSqlParameterSource()
                .addValue("adminId", adminId)
                .addValue("actor", actorUsername)
                .addValue("root", root)
                .addValue("method", method)
                .addValue("path", path)
                .addValue("status", status)
                .addValue("body", requestBodyJson)
                .addValue("ip", ip)
                .addValue("createdAt", Timestamp.valueOf(createdAt)));
    }

    /** 최신순. actor·beforeId가 없으면 그 조건을 빼고 조회 (조건 문장은 고정, 값은 파라미터로만) */
    public List<AuditLogEntry> find(@Nullable String actor, @Nullable Long beforeId, int limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT id, actor_username, root, method, path, status, request_body, ip, created_at
                FROM admin_audit_log
                WHERE 1 = 1
                """);
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("limit", limit);
        if (actor != null) {
            sql.append(" AND actor_username = :actor");
            params.addValue("actor", actor);
        }
        if (beforeId != null) {
            sql.append(" AND id < :beforeId");
            params.addValue("beforeId", beforeId);
        }
        sql.append(" ORDER BY id DESC LIMIT :limit");

        return jdbc.query(sql.toString(), params, (rs, rowNum) -> {
            String body = rs.getString("request_body");
            return new AuditLogEntry(
                    rs.getLong("id"),
                    rs.getString("actor_username"),
                    rs.getBoolean("root"),
                    rs.getString("method"),
                    rs.getString("path"),
                    rs.getInt("status"),
                    body == null ? null : objectMapper.readTree(body),
                    rs.getString("ip"),
                    rs.getTimestamp("created_at").toLocalDateTime());
        });
    }
}
