package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Immutable cancellation or no-show fee owed by a customer, payable on their next completed ride
 * and credited (after 20% platform commission) to the captain who lost their time.
 */
public final class OutstandingFee {
    private final Money amount;
    private final Captain owedToCaptain;
    private final String sourceRideId;
    private final CancellationReason reason;
    private final LocalDateTime incurredAt;

    public OutstandingFee(Money amount, Captain owedToCaptain, String sourceRideId,
                          CancellationReason reason, LocalDateTime incurredAt) {
        this.amount = Objects.requireNonNull(amount, "Fee amount cannot be null");
        if (amount.isZero()) {
            throw new IllegalArgumentException("Outstanding fee amount must be positive");
        }
        this.owedToCaptain = Objects.requireNonNull(owedToCaptain, "Owed captain cannot be null");
        if (sourceRideId == null || sourceRideId.isBlank()) {
            throw new IllegalArgumentException("Source ride ID cannot be blank");
        }
        this.sourceRideId = sourceRideId;
        this.reason = Objects.requireNonNull(reason, "Reason cannot be null");
        this.incurredAt = Objects.requireNonNull(incurredAt, "Incurred time cannot be null");
    }

    public Money getAmount() {
        return amount;
    }

    public Captain getOwedToCaptain() {
        return owedToCaptain;
    }

    public String getSourceRideId() {
        return sourceRideId;
    }

    public CancellationReason getReason() {
        return reason;
    }

    public LocalDateTime getIncurredAt() {
        return incurredAt;
    }

    @Override
    public String toString() {
        return String.format("%s (%s from %s owed to %s)",
                amount, reason.name(), sourceRideId, owedToCaptain.getId());
    }
}
