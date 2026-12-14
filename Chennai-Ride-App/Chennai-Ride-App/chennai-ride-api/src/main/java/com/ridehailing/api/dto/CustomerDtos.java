package com.ridehailing.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

public final class CustomerDtos {
    private CustomerDtos() {
    }

    @Schema(description = "Customer registration payload")
    public record RegisterCustomerRequest(
            @NotBlank(message = "Customer name is required")
            @Schema(example = "Karthik Subramanian")
            String name,
            @NotBlank(message = "Phone number is required")
            @Pattern(regexp = "^\\+91 \\d{5} \\d{5}$", message = "Phone must match '+91 98401 23456'")
            @Schema(example = "+91 98409 12345")
            String phone,
            @NotNull(message = "Initial location is required")
            @Valid
            LocationInputDto location,
            @NotBlank(message = "UPI ID is required")
            @Schema(example = "karthik@okhdfcbank")
            String upiId,
            @DecimalMin(value = "0.00", message = "Initial wallet balance cannot be negative")
            @Schema(example = "500.00")
            BigDecimal initialWalletBalance
    ) {
    }

    @Schema(description = "Wallet top-up request (max ₹10,000 per top-up)")
    public record WalletTopUpRequest(
            @NotNull(message = "Amount is required")
            @DecimalMin(value = "1.00", message = "Top-up amount must be at least ₹1.00")
            @Schema(example = "500.00")
            BigDecimal amount
    ) {
    }

    @Schema(description = "Customer profile response")
    public record CustomerResponse(
            @Schema(example = "CUS-1001")
            String id,
            @Schema(example = "Arun Kumar")
            String name,
            @Schema(example = "+91 98401 11111")
            String phone,
            LocationResponseDto location,
            @Schema(example = "arun@okhdfcbank")
            String upiId,
            @Schema(example = "₹2,000.00")
            String walletBalance,
            @Schema(example = "₹0.00")
            String outstandingFees,
            @Schema(example = "5.00")
            double averageRating,
            int ratingCount,
            Set<String> usedCoupons,
            List<String> rideIds
    ) {
    }

    @Schema(description = "Customer wallet balance summary")
    public record WalletBalanceResponse(
            @Schema(example = "CUS-1001")
            String customerId,
            @Schema(example = "₹2,000.00")
            String balance,
            @Schema(example = "₹0.00")
            String outstandingFees
    ) {
    }
}
