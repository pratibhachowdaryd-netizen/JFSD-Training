package com.ridehailing.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Standardized API error payload")
public record ApiErrorResponse(
        @Schema(example = "2026-12-14T09:15:00")
        LocalDateTime timestamp,
        @Schema(example = "400")
        int status,
        @Schema(example = "INVALID_BOOKING")
        String code,
        @Schema(example = "Auto cannot carry 4 passengers (max 3)")
        String message,
        @Schema(example = "/api/v1/rides")
        String path,
        List<String> details
) {
}
