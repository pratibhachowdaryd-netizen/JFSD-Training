package com.example.approval.dto.request;

import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of PUT /api/requests/{id}. Only DRAFT requests can be updated. */
@Schema(description = "Update an existing DRAFT approval request")
public record UpdateRequestDto(
        @Schema(description = "Updated request title", example = "New workstation for data team", maxLength = 120)
        @NotBlank @Size(max = 120) String title,
        @Schema(description = "Updated description", example = "Updated hardware specification for analytics team", maxLength = 2000)
        @NotBlank @Size(max = 2000) String description,
        @Schema(description = "Updated category", example = "IT")
        @NotNull RequestCategory category,
        @Schema(description = "Updated priority", example = "HIGH")
        @NotNull RequestPriority priority) {
}
