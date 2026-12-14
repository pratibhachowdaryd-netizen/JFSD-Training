package com.ridehailing.api.dto;

import com.ridehailing.model.vehicle.VehicleType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ReportDtos {
    private ReportDtos() {
    }

    public record VehicleTypeResponse(
            VehicleType type,
            String displayName,
            int seatCapacity,
            String baseFare,
            String perKmRate,
            String perMinuteRate,
            String minimumFare,
            String lateCancelFee,
            String noShowFee,
            double averageSpeedKmph,
            double peakSpeedKmph
    ) {
    }

    public record DayEarningsResponse(
            String captainId,
            String captainName,
            LocalDate date,
            int ridesCompleted,
            String grossRideAmount,
            String rideCaptainEarnings,
            String noShowFeeEarnings,
            String totalCaptainEarnings,
            String platformCommission,
            String gstCollected,
            String cashCollected,
            String digitalCollected,
            String duesAdded
    ) {
    }

    public record EarningsReportResponse(
            String totalPaidByCustomers,
            String totalCaptainEarnings,
            String totalPlatformCommission,
            String totalGst,
            String totalCashCollected,
            String totalDigitalCollected,
            boolean booksBalanced,
            List<DayEarningsResponse> captainDayEarnings
    ) {
    }

    public record NotificationEntryResponse(
            LocalDateTime timestamp,
            String channel,
            String userId,
            String userName,
            String event,
            String message
    ) {
    }

    @Schema(description = "Advance the simulated clock forward by minutes")
    public record ClockAdvanceRequest(
            @Min(value = 1, message = "Minutes must be >= 1")
            @Schema(example = "5")
            long minutes
    ) {
    }

    @Schema(description = "Toggle simulated UPI bank outage")
    public record UpiOutageRequest(
            @NotBlank(message = "Bank handle is required")
            @Schema(example = "okicici")
            String bankHandle,
            @Schema(example = "true")
            boolean active
    ) {
    }

    @Schema(description = "Protected dev/demo OTP inspection response")
    public record DevOtpResponse(
            String rideId,
            String customerId,
            String otp,
            String note
    ) {
    }
}
