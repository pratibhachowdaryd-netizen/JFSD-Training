package com.example.approval.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** Optional body of POST /api/requests/{id}/approve and /reject. */
@Schema(description = "Optional approval or rejection reason")
public record RequestDecisionDto(
        @Schema(description = "Decision rationale", example = "Budget available in Q4", maxLength = 1000)
        @Size(max = 1000) String reason) {
}
