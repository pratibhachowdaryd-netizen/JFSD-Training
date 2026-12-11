package com.approvalflow.dto;

public record DecisionRequestDto(
    String reviewerUserId,
    String reason
) {}
