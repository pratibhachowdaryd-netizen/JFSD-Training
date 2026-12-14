package com.ridehailing.api.dto;

import com.ridehailing.model.user.CaptainStatus;
import com.ridehailing.model.vehicle.VehicleType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public final class CaptainDtos {
    private CaptainDtos() {
    }

    @Schema(description = "Captain and vehicle registration payload")
    public record RegisterCaptainRequest(
            @NotBlank(message = "Captain name is required")
            @Schema(example = "Suresh Babu")
            String name,
            @NotBlank(message = "Phone number is required")
            @Pattern(regexp = "^\\+91 \\d{5} \\d{5}$", message = "Phone must match '+91 98401 23456'")
            @Schema(example = "+91 98412 54321")
            String phone,
            @NotNull(message = "Vehicle type is required")
            @Schema(example = "CAB_ECONOMY")
            VehicleType vehicleType,
            @NotBlank(message = "Registration number is required")
            @Pattern(regexp = "^TN-\\d{2}-[A-Z]{1,2}-\\d{4}$", message = "Plate must match TN-09-AB-1234")
            @Schema(example = "TN-09-CD-4321")
            String registrationNumber,
            @NotBlank(message = "Vehicle model is required")
            @Schema(example = "Maruti Dzire")
            String vehicleModel,
            @Schema(example = "White")
            String vehicleColour,
            @DecimalMin(value = "1.0", message = "Preferred trip distance must be positive")
            @DecimalMax(value = "60.0", message = "Preferred trip distance cannot exceed 60 km")
            @Schema(example = "45.0")
            Double maxPreferredTripKm
    ) {
    }

    @Schema(description = "Go-online request setting captain's current location")
    public record GoOnlineRequest(
            @NotNull(message = "Location is required")
            @Valid
            LocationInputDto location
    ) {
    }

    @Schema(description = "Captain profile and status response")
    public record CaptainResponse(
            @Schema(example = "CAP-2001")
            String id,
            @Schema(example = "Murugan K")
            String name,
            @Schema(example = "+91 98410 10001")
            String phone,
            CaptainStatus status,
            LocationResponseDto location,
            VehicleType vehicleType,
            @Schema(example = "TN-09-AB-1101")
            String registrationNumber,
            @Schema(example = "Bike (Black Honda Shine, TN-09-AB-1101)")
            String vehicleSummary,
            double maxPreferredTripKm,
            @Schema(example = "₹0.00")
            String duesOwed,
            boolean blockedForCash,
            double averageRating,
            int ratingCount,
            boolean flagged,
            double acceptanceRate
    ) {
    }

    @Schema(description = "Captain rating summary")
    public record CaptainRatingResponse(
            @Schema(example = "CAP-2003")
            String captainId,
            @Schema(example = "Senthil R")
            String captainName,
            double averageRating,
            int ratingCount,
            boolean flagged,
            double acceptanceRate
    ) {
    }
}
