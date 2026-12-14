package com.ridehailing.model.vehicle;

/**
 * Intermediate abstract class in multilevel inheritance: Vehicle -> Cab -> CabEconomy / CabPremium.
 */
public abstract class Cab extends Vehicle {
    protected Cab(String registrationNumber, String model) {
        super(registrationNumber, model);
    }

    protected Cab(String registrationNumber, String model, String colour) {
        super(registrationNumber, model, colour);
    }

    @Override
    public double averageSpeedKmph() {
        return 40.0;
    }

    @Override
    public double peakSpeedKmph() {
        return 32.0;
    }

    public abstract int luggageCapacity();

    public boolean hasAirConditioning() {
        return true;
    }

    @Override
    public String toString() {
        return super.toString() + " [AC, Luggage: " + luggageCapacity() + " bags]";
    }
}
