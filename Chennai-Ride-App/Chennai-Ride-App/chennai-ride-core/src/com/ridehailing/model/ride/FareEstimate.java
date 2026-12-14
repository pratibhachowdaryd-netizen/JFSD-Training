package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.VehicleType;

import java.util.Objects;

/**
 * Immutable upfront fare estimate for a route and vehicle type.
 */
public final class FareEstimate {
    private final VehicleType vehicleType;
    private final double distanceKm;
    private final long estimatedMinutes;
    private final double surgeMultiplier;
    private final Money baseFareBeforeSurge;
    private final Money surgeCharge;
    private final Money nightCharge;
    private final Money estimatedSubtotal;
    private final Money estimatedGst;
    private final Money estimatedTotal;

    public FareEstimate(VehicleType vehicleType, double distanceKm, long estimatedMinutes,
                        double surgeMultiplier, Money baseFareBeforeSurge, Money surgeCharge,
                        Money nightCharge, Money estimatedSubtotal, Money estimatedGst,
                        Money estimatedTotal) {
        this.vehicleType = Objects.requireNonNull(vehicleType);
        this.distanceKm = distanceKm;
        this.estimatedMinutes = estimatedMinutes;
        this.surgeMultiplier = surgeMultiplier;
        this.baseFareBeforeSurge = Objects.requireNonNull(baseFareBeforeSurge);
        this.surgeCharge = Objects.requireNonNull(surgeCharge);
        this.nightCharge = Objects.requireNonNull(nightCharge);
        this.estimatedSubtotal = Objects.requireNonNull(estimatedSubtotal);
        this.estimatedGst = Objects.requireNonNull(estimatedGst);
        this.estimatedTotal = Objects.requireNonNull(estimatedTotal);
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public long getEstimatedMinutes() {
        return estimatedMinutes;
    }

    public double getSurgeMultiplier() {
        return surgeMultiplier;
    }

    public Money getBaseFareBeforeSurge() {
        return baseFareBeforeSurge;
    }

    public Money getSurgeCharge() {
        return surgeCharge;
    }

    public Money getNightCharge() {
        return nightCharge;
    }

    public Money getEstimatedSubtotal() {
        return estimatedSubtotal;
    }

    public Money getEstimatedGst() {
        return estimatedGst;
    }

    public Money getEstimatedTotal() {
        return estimatedTotal;
    }

    @Override
    public String toString() {
        return String.format("%-12s | %5.2f km | %2d min | Surge %.1fx | Total %s (incl. GST %s)",
                vehicleType.getDisplayName(), distanceKm, estimatedMinutes, surgeMultiplier,
                estimatedTotal, estimatedGst);
    }
}
