package com.example.approval.dto.request;

import com.example.approval.model.enums.ActorRole;
import io.swagger.v3.oas.annotations.media.Schema;

/** A person shown inside a request response (creator, reviewer, decider, history actor). */
@Schema(description = "Actor snapshot inside a request")
public record RequestActorDto(
        @Schema(description = "User ObjectId string (null for SYSTEM actions)", example = "6744b0a1f1a2b3c4d5e6f004")
        String userId,
        @Schema(description = "Actor display name", example = "Asha Nair")
        String name,
        @Schema(description = "Actor role (when recorded)", example = "USER")
        ActorRole role) {
}
