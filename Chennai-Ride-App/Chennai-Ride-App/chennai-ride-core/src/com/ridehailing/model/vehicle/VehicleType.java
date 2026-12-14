package com.ridehailing.model.vehicle;

import com.ridehailing.model.common.Money;

/**
 * Supported vehicle categories with display labels, capacities, and cancellation/no-show fees.
 */
public enum VehicleType {
    BIKE("Bike", 1, Money.of(20), Money.of(25)),
    AUTO("Auto", 3, Money.of(30), Money.of(30)),
    CAB_ECONOMY("Cab Economy", 4, Money.of(30), Money.of(40)),
    CAB_PREMIUM("Cab Premium", 6, Money.of(30), Money.of(50));

    private final String displayName;
    private final int seatCapacity;
    private final Money lateCancelFee;
    private final Money noShowFee;

    VehicleType(String displayName, int seatCapacity, Money lateCancelFee, Money noShowFee) {
        this.displayName = displayName;
        this.seatCapacity = seatCapacity;
        this.lateCancelFee = lateCancelFee;
        this.noShowFee = noShowFee;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getSeatCapacity() {
        return seatCapacity;
    }

    public Money getLateCancelFee() {
        return lateCancelFee;
    }

    public Money getNoShowFee() {
        return noShowFee;
    }

    public boolean canCarry(int passengers) {
        return passengers >= 1 && passengers <= seatCapacity;
    }
}
