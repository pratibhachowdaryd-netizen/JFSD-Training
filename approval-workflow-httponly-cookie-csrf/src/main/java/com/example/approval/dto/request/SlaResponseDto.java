package com.example.approval.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "SLA tracking details for a submitted request")
public record SlaResponseDto(
        @Schema(description = "SLA deadline in UTC", example = "2026-11-30T10:00:00Z")
        Instant dueAt,
        @Schema(description = "Whether the SLA was breached", example = "false")
        Boolean breached,
        @Schema(description = "Timestamp when SLA breach occurred, if any")
        Instant breachedAt) {
}
