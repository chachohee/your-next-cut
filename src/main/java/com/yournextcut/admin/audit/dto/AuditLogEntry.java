package com.yournextcut.admin.audit.dto;

import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

public record AuditLogEntry(
        long id,
        String actor,
        boolean root,
        String method,
        String path,
        int status,
        @Nullable JsonNode requestBody,
        @Nullable String ip,
        LocalDateTime createdAt) {
}
