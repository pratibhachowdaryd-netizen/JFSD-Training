package com.example.approval.dto.common;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** Standard success envelope: { success, message, data, timestamp }. */
@Schema(description = "Standard API success response envelope")
public record ApiResponse<T>(
        @Schema(description = "Indicates whether the request succeeded", example = "true")
        boolean success,
        @Schema(description = "Human-readable result message", example = "Operation successful")
        String message,
        @Schema(description = "Response payload")
        T data,
        @Schema(description = "UTC timestamp when the response was generated", example = "2026-12-14T05:30:00Z")
        Instant timestamp) {

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data, Instant.now());
    }
}
