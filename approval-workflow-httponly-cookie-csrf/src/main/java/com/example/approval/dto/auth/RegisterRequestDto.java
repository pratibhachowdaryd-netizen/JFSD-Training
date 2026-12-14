package com.example.approval.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of POST /api/auth/register. Role is NOT accepted from the client - the server assigns USER. */
@Schema(description = "Self-registration payload (server always assigns role USER)")
public record RegisterRequestDto(
        @Schema(description = "Full name", example = "Neha Verma", maxLength = 100)
        @NotBlank @Size(max = 100) String name,
        @Schema(description = "Unique email address", example = "neha@approvalflow.test", maxLength = 180)
        @NotBlank @Email @Size(max = 180) String email,
        @Schema(description = "Plaintext password (8-100 chars, hashed with BCrypt)", example = "Password@123", minLength = 8, maxLength = 100)
        @NotBlank @Size(min = 8, max = 100) String password) {
}
