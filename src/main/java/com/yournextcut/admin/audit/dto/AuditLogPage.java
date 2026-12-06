package com.yournextcut.admin.audit.dto;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** nextBeforeId: 다음 페이지를 읽을 때 넘길 값. 마지막 페이지면 null */
public record AuditLogPage(List<AuditLogEntry> items, @Nullable Long nextBeforeId) {
}
