package com.ridehailing.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Geographic coordinate response")
public record LocationResponseDto(
        @Schema(example = "Egmore")
        String name,
        @Schema(example = "13.0732")
        double latitude,
        @Schema(example = "80.2609")
        double longitude
) {
}
