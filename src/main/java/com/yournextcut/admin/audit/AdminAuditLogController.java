package com.yournextcut.admin.audit;

import com.yournextcut.admin.audit.dto.AuditLogEntry;
import com.yournextcut.admin.audit.dto.AuditLogPage;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 수정 이력 조회, 루트 전용 (SecurityConfig, api.md 4.0-4) */
@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
public class AdminAuditLogController {

    private static final int MAX_SIZE = 100;

    private final AdminAuditLogRepository auditLogRepository;

    @GetMapping
    public AuditLogPage list(@RequestParam(required = false) @Nullable String actor,
                             @RequestParam(required = false) @Nullable Long beforeId,
                             @RequestParam(defaultValue = "50") int size) {
        int limit = Math.clamp(size, 1, MAX_SIZE);
        // 한 개 더 읽어 다음 페이지가 있는지 확인
        List<AuditLogEntry> rows = auditLogRepository.find(actor == null || actor.isBlank() ? null : actor,
                beforeId, limit + 1);
        if (rows.size() <= limit) {
            return new AuditLogPage(rows, null);
        }
        List<AuditLogEntry> page = rows.subList(0, limit);
        return new AuditLogPage(page, page.getLast().id());
    }
}
