package com.example.approval.dto.request;

import com.example.approval.model.enums.DecisionOutcome;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Final approval or rejection decision")
public record DecisionResponseDto(
        @Schema(description = "Decision outcome", example = "APPROVED")
        DecisionOutcome outcome,
        @Schema(description = "Reviewer or admin who made the decision")
        RequestActorDto by,
        @Schema(description = "Decision reason", example = "Budget available in Q4")
        String reason,
        @Schema(description = "Decision timestamp", example = "2026-10-06T11:00:00Z")
        Instant at) {
}
