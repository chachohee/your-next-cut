package com.yournextcut.event.dto;

import com.yournextcut.event.EventType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record RecordEventRequest(
        @NotNull EventType type,
        @Nullable @Size(max = 100) String utmSource,
        @Nullable @Size(max = 255) String path) {
}
