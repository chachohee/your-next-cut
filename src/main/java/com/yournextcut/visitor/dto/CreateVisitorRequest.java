package com.yournextcut.visitor.dto;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** 첫 유입 경로. 직접 접속이면 모두 null */
public record CreateVisitorRequest(
        @Nullable @Size(max = 100) String utmSource,
        @Nullable @Size(max = 100) String utmMedium,
        @Nullable @Size(max = 100) String utmCampaign) {
}
