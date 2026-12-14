package com.ridehailing.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Location specified either by a Chennai landmark name (e.g., 'Egmore', 'Tambaram') or explicit coordinates")
public record LocationInputDto(
        @NotBlank(message = "Location name is required")
        @Schema(example = "Egmore", description = "Chennai landmark name or custom label")
        String name,
        @Schema(example = "13.0732", description = "Optional latitude (resolved automatically if name matches ChennaiPlaces)")
        Double latitude,
        @Schema(example = "80.2609", description = "Optional longitude (resolved automatically if name matches ChennaiPlaces)")
        Double longitude
) {
}
