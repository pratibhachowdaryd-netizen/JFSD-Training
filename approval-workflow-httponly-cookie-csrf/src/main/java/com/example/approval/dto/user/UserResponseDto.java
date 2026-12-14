package com.example.approval.dto.user;

import com.example.approval.model.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;

/** Safe user view - passwordHash is intentionally NOT included. */
@Schema(description = "Public user profile (passwordHash is never exposed)")
public record UserResponseDto(
        @Schema(description = "MongoDB ObjectId string", example = "6744b0a1f1a2b3c4d5e6f004")
        String id,
        @Schema(description = "Full name", example = "Asha Nair")
        String name,
        @Schema(description = "Email address", example = "asha@approvalflow.test")
        String email,
        @Schema(description = "Assigned role", example = "USER")
        Role role,
        @Schema(description = "Account active status", example = "true")
        boolean active,
        @Schema(description = "Active request count", example = "1")
        int activeRequestCount) {
}
