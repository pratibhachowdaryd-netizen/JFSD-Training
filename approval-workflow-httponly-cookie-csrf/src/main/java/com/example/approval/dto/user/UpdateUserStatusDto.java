package com.example.approval.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** Body of PATCH /api/users/{id}/active. */
@Schema(description = "Activate or deactivate a user account")
public record UpdateUserStatusDto(
        @Schema(description = "Whether the user account is active", example = "true")
        @NotNull Boolean active) {
}
