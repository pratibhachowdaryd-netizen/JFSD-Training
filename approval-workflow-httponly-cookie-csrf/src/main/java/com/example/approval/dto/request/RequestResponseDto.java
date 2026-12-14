package com.example.approval.dto.request;

import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import com.example.approval.model.enums.RequestStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** Full request view returned by every /api/requests endpoint. */
@Schema(description = "Full approval request representation")
public record RequestResponseDto(
        @Schema(description = "MongoDB ObjectId string", example = "6744c0a1f1a2b3c4d5e6f703")
        String id,
        @Schema(description = "Unique human-readable request number", example = "REQ-2026-000003")
        String requestNo,
        @Schema(description = "Request title", example = "New laptop for data team")
        String title,
        @Schema(description = "Detailed description")
        String description,
        @Schema(description = "Request category", example = "IT")
        RequestCategory category,
        @Schema(description = "Request priority", example = "MEDIUM")
        RequestPriority priority,
        @Schema(description = "Current workflow status", example = "PENDING")
        RequestStatus status,
        @Schema(description = "Creator snapshot")
        RequestActorDto createdBy,
        @Schema(description = "Assigned reviewer snapshot")
        RequestActorDto assignedReviewer,
        @Schema(description = "Submission timestamp")
        Instant submittedAt,
        @Schema(description = "Embedded SLA tracking information")
        SlaResponseDto sla,
        @Schema(description = "Escalation timestamp")
        Instant escalatedAt,
        @Schema(description = "Embedded decision object")
        DecisionResponseDto decision,
        @Schema(description = "Close timestamp")
        Instant closedAt,
        @Schema(description = "Whether the request is archived", example = "false")
        Boolean archived,
        @Schema(description = "Archive timestamp")
        Instant archivedAt,
        @Schema(description = "Whether the request is soft-deleted", example = "false")
        Boolean deleted,
        @Schema(description = "Soft-delete timestamp")
        Instant deletedAt,
        @Schema(description = "Embedded audit trail")
        List<HistoryEntryResponseDto> history,
        @Schema(description = "Creation timestamp")
        Instant createdAt,
        @Schema(description = "Last update timestamp")
        Instant updatedAt,
        @Schema(description = "Document version counter", example = "1")
        Long version) {
}
