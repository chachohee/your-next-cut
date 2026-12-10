package com.yournextcut.story.admin.dto;

import com.yournextcut.story.admin.GraphValidator.Check;
import com.yournextcut.story.admin.GraphValidator.ValidationResult;
import java.util.List;

public record ValidationResponse(boolean valid, List<Check> checks) {

    public static ValidationResponse from(ValidationResult result) {
        return new ValidationResponse(result.valid(), result.checks());
    }
}
