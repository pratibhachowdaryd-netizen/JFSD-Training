package com.ridehailing.api.dto;

import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.vehicle.VehicleType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

public final class RideDtos {
    private RideDtos() {
    }

    @Schema(description = "Request fare estimates across all vehicle types")
    public record FareEstimateRequest(
            @NotNull(message = "Pickup location is required")
            @Valid
            LocationInputDto pickup,
            @NotNull(message = "Drop location is required")
            @Valid
            LocationInputDto drop
    ) {
    }

    @Schema(description = "Fare estimate for a single vehicle type")
    public record FareEstimateResponse(
            VehicleType vehicleType,
            String displayName,
            double distanceKm,
            long estimatedMinutes,
            double surgeMultiplier,
            String baseFareBeforeSurge,
            String surgeCharge,
            String nightCharge,
            String estimatedSubtotal,
            String estimatedGst,
            String estimatedTotal
    ) {
    }

    @Schema(description = "Book a new ride")
    public record BookRideRequest(
            @NotBlank(message = "Customer ID is required")
            @Schema(example = "CUS-1001")
            String customerId,
            @NotNull(message = "Pickup location is required")
            @Valid
            LocationInputDto pickup,
            @NotNull(message = "Drop location is required")
            @Valid
            LocationInputDto drop,
            @NotNull(message = "Vehicle type is required")
            @Schema(example = "CAB_ECONOMY")
            VehicleType vehicleType,
            @Min(value = 1, message = "At least 1 passenger is required")
            @Max(value = 6, message = "Maximum 6 passengers")
            @Schema(example = "2")
            int passengers,
            @Schema(example = "WALLET", description = "Optional payment method; defaults to CASH if omitted")
            PaymentMethod paymentMethod,
            @Schema(example = "FIRSTRIDE", description = "Optional promo coupon code")
            String couponCode
    ) {
    }

    @Schema(description = "Verify OTP request")
    public record VerifyOtpRequest(
            @NotBlank(message = "OTP is required")
            @Schema(example = "1234")
            String otp
    ) {
    }

    @Schema(description = "OTP verification check result")
    public record VerifyOtpResponse(
            String rideId,
            boolean valid,
            String message
    ) {
    }

    @Schema(description = "Start ride with customer OTP")
    public record StartRideRequest(
            @NotBlank(message = "OTP is required")
            @Schema(example = "1234")
            String otp
    ) {
    }

    @Schema(description = "Change destination mid-trip (allowed once)")
    public record ChangeDestinationRequest(
            @NotNull(message = "New drop location is required")
            @Valid
            LocationInputDto newDrop
    ) {
    }

    @Schema(description = "Pay or retry payment for a ride")
    public record PaymentRequest(
            @NotNull(message = "Payment method is required")
            @Schema(example = "UPI")
            PaymentMethod paymentMethod
    ) {
    }

    @Schema(description = "Cancel ride request")
    public record CancelRideRequest(
            @NotNull(message = "Cancelling party is required")
            @Schema(example = "CUSTOMER", description = "CUSTOMER for customer cancellation, CAPTAIN for no-show")
            CancellationReason.Party party
    ) {
    }

    @Schema(description = "Submit 1-5 star rating for a completed ride")
    public record RateRideRequest(
            @Min(value = 1, message = "Stars must be between 1 and 5")
            @Max(value = 5, message = "Stars must be between 1 and 5")
            @Schema(example = "5")
            int stars
    ) {
    }

    public record TimelineEntryDto(
            LocalDateTime timestamp,
            RideStatus status,
            String note
    ) {
    }

    public record FareReceiptResponse(
            double actualDistanceKm,
            long actualMinutes,
            long waitingMinutes,
            double surgeMultiplier,
            boolean nightRide,
            String baseFare,
            String distanceFare,
            String timeFare,
            String minimumFareAdjustment,
            String waitingCharge,
            String surgeCharge,
            String nightCharge,
            String tripFare,
            String couponCode,
            String couponDiscount,
            String previousFeesTotal,
            String subtotal,
            String gst,
            String total
    ) {
    }

    @Schema(description = "Public ride representation (internal OTP is never exposed)")
    public record RideResponse(
            String id,
            RideStatus status,
            String customerId,
            String customerName,
            String captainId,
            String captainName,
            VehicleType vehicleType,
            int passengers,
            LocationResponseDto pickup,
            LocationResponseDto drop,
            double lockedSurgeMultiplier,
            PaymentMethod requestedPaymentMethod,
            PaymentMethod paymentMethodUsed,
            FareEstimateResponse fareEstimate,
            FareReceiptResponse receipt,
            CancellationReason cancellationReason,
            String cancellationFee,
            LocalDateTime assignedAt,
            LocalDateTime expectedArrivalAt,
            LocalDateTime arrivedAt,
            LocalDateTime startedAt,
            LocalDateTime expectedDropAt,
            LocalDateTime completedAt,
            List<String> offerLog,
            List<TimelineEntryDto> timeline
    ) {
    }

    public record PaymentResultResponse(
            String rideId,
            RideStatus rideStatus,
            PaymentMethod paymentMethod,
            PaymentStatus paymentStatus,
            String message,
            FareReceiptResponse receipt
    ) {
    }
}
