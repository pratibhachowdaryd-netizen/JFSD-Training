package com.example.approval.dto.request;

import com.example.approval.model.enums.HistoryAction;
import com.example.approval.model.enums.RequestStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Single audit history entry embedded in a request")
public record HistoryEntryResponseDto(
        @Schema(description = "Action performed", example = "SUBMITTED")
        HistoryAction action,
        @Schema(description = "Previous workflow status", example = "DRAFT")
        RequestStatus fromStatus,
        @Schema(description = "New workflow status", example = "PENDING")
        RequestStatus toStatus,
        @Schema(description = "User or SYSTEM actor who performed the action")
        RequestActorDto performedBy,
        @Schema(description = "Optional remarks")
        String remarks,
        @Schema(description = "Timestamp of the action", example = "2026-10-05T09:20:00Z")
        Instant at) {
}
