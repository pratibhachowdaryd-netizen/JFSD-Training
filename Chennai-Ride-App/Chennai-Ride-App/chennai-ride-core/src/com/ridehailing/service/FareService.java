package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.model.vehicle.Vehicle;
import com.ridehailing.model.vehicle.VehicleType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Calculates surge multipliers, upfront fare estimates, travel times, and final immutable receipts.
 */
public class FareService {
    private static final BigDecimal MAX_SURGE = new BigDecimal("2.0");
    private static final BigDecimal PEAK_BONUS = new BigDecimal("0.1");
    private static final BigDecimal HOTSPOT_BONUS = new BigDecimal("0.3");
    private static final BigDecimal ZERO_SUPPLY_BONUS = new BigDecimal("0.5");
    private static final BigDecimal DEMAND_WEIGHT = new BigDecimal("0.25");

    private final Map<VehicleType, Vehicle> rateCardVehicles = new EnumMap<>(VehicleType.class);

    public FareService() {
        rateCardVehicles.put(VehicleType.BIKE, new Bike("TN-01-AA-0001", "Reference Bike"));
        rateCardVehicles.put(VehicleType.AUTO, new Auto("TN-01-AA-0002", "Reference Auto"));
        rateCardVehicles.put(VehicleType.CAB_ECONOMY, new CabEconomy("TN-01-AA-0003", "Reference Economy"));
        rateCardVehicles.put(VehicleType.CAB_PREMIUM, new CabPremium("TN-01-AA-0004", "Reference Premium"));
    }

    public Vehicle getReferenceVehicle(VehicleType type) {
        Objects.requireNonNull(type, "VehicleType cannot be null");
        return rateCardVehicles.get(type);
    }

    public double calculateSurge(Location pickup, VehicleType type, LocalDateTime at,
                                 int openRequestsNearPickup, int freeCaptainsNearPickup) {
        Objects.requireNonNull(pickup, "Pickup cannot be null");
        Objects.requireNonNull(type, "Vehicle type cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");
        if (openRequestsNearPickup < 0 || freeCaptainsNearPickup < 0) {
            throw new IllegalArgumentException("Demand and supply counts cannot be negative");
        }

        BigDecimal surge = BigDecimal.ONE;
        if (ServiceArea.isPeakHour(at)) {
            surge = surge.add(PEAK_BONUS);
            if (ServiceArea.isHotspot(pickup)) {
                surge = surge.add(HOTSPOT_BONUS);
            }
        }
        int demand = openRequestsNearPickup + 1;
        int supply = freeCaptainsNearPickup;
        if (supply == 0) {
            surge = surge.add(ZERO_SUPPLY_BONUS);
        } else if (demand > supply) {
            BigDecimal excessRatio = BigDecimal.valueOf(demand - supply)
                    .divide(BigDecimal.valueOf(supply), 6, RoundingMode.HALF_UP);
            surge = surge.add(DEMAND_WEIGHT.multiply(excessRatio));
        }
        surge = surge.setScale(1, RoundingMode.HALF_UP);
        if (surge.compareTo(MAX_SURGE) > 0) {
            surge = MAX_SURGE;
        }
        return surge.doubleValue();
    }

    public long estimateTravelMinutes(Location from, Location to, Vehicle vehicle, LocalDateTime at) {
        double km = from.distanceTo(to);
        boolean peak = ServiceArea.isPeakHour(at);
        boolean congested = ServiceArea.isCongestedZone(from) || ServiceArea.isCongestedZone(to);
        return vehicle.travelMinutes(km, peak, congested);
    }

    public FareEstimate estimateFare(Location pickup, Location drop, VehicleType type, LocalDateTime at,
                                     int openRequestsNearPickup, int freeCaptainsNearPickup) {
        Vehicle refVehicle = getReferenceVehicle(type);
        double distanceKm = pickup.distanceTo(drop);
        long minutes = estimateTravelMinutes(pickup, drop, refVehicle, at);
        double surge = calculateSurge(pickup, type, at, openRequestsNearPickup, freeCaptainsNearPickup);

        Money baseBeforeSurge = refVehicle.calculateBaseFare(distanceKm, minutes);
        BigDecimal surgeDelta = BigDecimal.valueOf(surge).subtract(BigDecimal.ONE);
        Money surgeCharge = baseBeforeSurge.times(surgeDelta);
        Money nightCharge = ServiceArea.isNightHour(at)
                ? baseBeforeSurge.plus(surgeCharge).percent(FareReceipt.NIGHT_SURCHARGE_PERCENT)
                : Money.ZERO;
        Money subtotal = baseBeforeSurge.plus(surgeCharge).plus(nightCharge);
        Money gst = subtotal.percent(FareReceipt.GST_PERCENT);
        Money total = subtotal.plus(gst);

        return new FareEstimate(type, distanceKm, minutes, surge,
                baseBeforeSurge, surgeCharge, nightCharge, subtotal, gst, total);
    }

    public FareReceipt buildReceipt(Vehicle vehicle, double distanceKm, long minutes, long waitingMinutes,
                                    double surgeMultiplier, boolean nightRide, String couponCode,
                                    List<OutstandingFee> previousFees) {
        return new FareReceipt(vehicle, distanceKm, minutes, waitingMinutes,
                surgeMultiplier, nightRide, couponCode, previousFees);
    }

    public FareReceipt buildReceipt(Ride ride, List<OutstandingFee> previousFees) {
        Objects.requireNonNull(ride, "Ride cannot be null");
        if (ride.getCaptain() == null) {
            throw new IllegalStateException("Cannot build receipt for ride without an assigned captain");
        }
        boolean nightRide = ride.getStartedAt() != null && ServiceArea.isNightHour(ride.getStartedAt());
        return new FareReceipt(
                ride.getCaptain().getVehicle(),
                ride.actualDistanceKm(),
                ride.actualMinutes(),
                ride.getWaitingMinutes(),
                ride.getLockedSurgeMultiplier(),
                nightRide,
                ride.getRequest().getCouponCode(),
                previousFees
        );
    }
}
