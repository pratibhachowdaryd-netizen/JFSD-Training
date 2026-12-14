package com.ridehailing.model.vehicle;

import com.ridehailing.model.common.Money;

/**
 * Economy 4-seater AC cab.
 */
public final class CabEconomy extends Cab {
    private static final Money BASE_FARE = Money.of(50);
    private static final Money PER_KM = Money.of(14);
    private static final Money PER_MINUTE = Money.of("1.50");
    private static final Money MINIMUM_FARE = Money.of(80);

    public CabEconomy(String registrationNumber, String model) {
        super(registrationNumber, model);
    }

    public CabEconomy(String registrationNumber, String model, String colour) {
        super(registrationNumber, model, colour);
    }

    @Override
    public VehicleType getType() {
        return VehicleType.CAB_ECONOMY;
    }

    @Override
    public Money baseFare() {
        return BASE_FARE;
    }

    @Override
    public Money perKmRate() {
        return PER_KM;
    }

    @Override
    public Money perMinuteRate() {
        return PER_MINUTE;
    }

    @Override
    public Money minimumFare() {
        return MINIMUM_FARE;
    }

    @Override
    public int seatCapacity() {
        return 4;
    }

    @Override
    public int luggageCapacity() {
        return 2;
    }
}
