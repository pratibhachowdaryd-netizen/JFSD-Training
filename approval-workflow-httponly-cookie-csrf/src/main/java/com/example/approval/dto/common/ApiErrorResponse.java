package com.example.approval.dto.common;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;

/** Standard error envelope: { success:false, message, status, path, timestamp, errors }. */
@Schema(description = "Standard API error response envelope")
public record ApiErrorResponse(
        @Schema(description = "Always false for errors", example = "false")
        boolean success,
        @Schema(description = "Error summary message", example = "Validation failed")
        String message,
        @Schema(description = "HTTP status code", example = "400")
        int status,
        @Schema(description = "Request path that produced the error", example = "/api/requests")
        String path,
        @Schema(description = "UTC timestamp when the error occurred", example = "2026-12-14T05:30:00Z")
        Instant timestamp,
        @Schema(description = "Field-level validation errors, if any", example = "{\"title\": \"must not be blank\"}")
        Map<String, String> errors) {
}
