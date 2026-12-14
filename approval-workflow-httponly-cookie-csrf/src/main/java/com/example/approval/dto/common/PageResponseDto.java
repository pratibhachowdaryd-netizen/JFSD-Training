package com.example.approval.dto.common;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Generic page wrapper used by list endpoints. */
@Schema(description = "Paginated list response")
public record PageResponseDto<T>(
        @Schema(description = "Items on the current page")
        List<T> content,
        @Schema(description = "Zero-based page index", example = "0")
        int page,
        @Schema(description = "Page size", example = "20")
        int size,
        @Schema(description = "Total number of matching items", example = "12")
        long totalElements,
        @Schema(description = "Total number of pages", example = "1")
        int totalPages,
        @Schema(description = "True if this is the last page", example = "true")
        boolean last) {
}
