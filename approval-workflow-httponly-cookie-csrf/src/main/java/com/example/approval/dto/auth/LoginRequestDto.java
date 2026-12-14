package com.example.approval.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Body of POST /api/auth/login. */
@Schema(description = "Login credentials")
public record LoginRequestDto(
        @Schema(description = "Registered email address", example = "asha@approvalflow.test")
        @NotBlank @Email String email,
        @Schema(description = "Account password", example = "Password@123")
        @NotBlank String password) {
}
