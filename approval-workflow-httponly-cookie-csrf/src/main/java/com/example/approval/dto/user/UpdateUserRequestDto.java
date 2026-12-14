package com.example.approval.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of PUT /api/users/{id}. */
@Schema(description = "Update user name and email")
public record UpdateUserRequestDto(
        @Schema(description = "Updated full name", example = "Asha Nair", maxLength = 100)
        @NotBlank @Size(max = 100) String name,
        @Schema(description = "Updated unique email", example = "asha@approvalflow.test", maxLength = 180)
        @NotBlank @Email @Size(max = 180) String email) {
}
