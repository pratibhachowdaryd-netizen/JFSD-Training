package com.approvalflow.dto;

import com.approvalflow.enums.RequestCategory;
import com.approvalflow.enums.RequestPriority;

public record CreateRequestDto(
    String title,
    String description,
    RequestCategory category,
    RequestPriority priority,
    String createdByUserId
) {}
