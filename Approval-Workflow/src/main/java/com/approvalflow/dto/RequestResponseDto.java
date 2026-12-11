package com.approvalflow.dto;

import com.approvalflow.entity.ApprovalRequest;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

public record RequestResponseDto(
    String id,
    String requestNo,
    String title,
    String description,
    String category,
    String priority,
    String status,
    ApprovalRequest.UserSnapshot createdBy,
    ApprovalRequest.UserSnapshot assignedReviewer,
    Instant submittedAt,
    ApprovalRequest.SlaInfo sla,
    Instant escalatedAt,
    ApprovalRequest.Decision decision,
    Instant closedAt,
    boolean archived,
    boolean deleted,
    List<ApprovalRequest.HistoryEntry> history,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    int version
) {}
