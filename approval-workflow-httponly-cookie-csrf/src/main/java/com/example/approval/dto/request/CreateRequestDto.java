package com.example.approval.dto.request;

import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of POST /api/requests. createdBy is taken from the logged-in user, never from the body. */
@Schema(description = "Create a new DRAFT approval request")
public record CreateRequestDto(
        @Schema(description = "Short request title", example = "New laptop for data team", maxLength = 120)
        @NotBlank @Size(max = 120) String title,
        @Schema(description = "Detailed justification", example = "Laptop for new joiner in analytics", maxLength = 2000)
        @NotBlank @Size(max = 2000) String description,
        @Schema(description = "Request category", example = "IT")
        @NotNull RequestCategory category,
        @Schema(description = "Request priority", example = "HIGH")
        @NotNull RequestPriority priority) {
}
