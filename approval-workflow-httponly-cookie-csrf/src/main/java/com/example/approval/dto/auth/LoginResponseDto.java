package com.example.approval.dto.auth;

import com.example.approval.dto.user.UserResponseDto;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Returned by POST /api/auth/login in the cookie variant.
 * The JWT is NOT in the body - it is sent only in the HttpOnly "accessToken" cookie.
 */
@Schema(description = "Login response containing user profile (JWT is delivered only via HttpOnly accessToken cookie)")
public record LoginResponseDto(
        @Schema(description = "Authenticated user profile")
        UserResponseDto user) {
}
