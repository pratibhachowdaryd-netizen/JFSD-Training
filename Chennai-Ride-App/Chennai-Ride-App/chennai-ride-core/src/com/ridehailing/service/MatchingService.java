package com.ridehailing.service;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.CaptainStatus;
import com.ridehailing.model.vehicle.VehicleType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Evaluates captain eligibility against all 6 matching rules and dispatches offers nearest-first.
 */
public class MatchingService {
    public static final double MATCH_RADIUS_KM = 7.5;
    public static final int MAX_REJECTIONS = 3;

    private final FareService fareService;

    public MatchingService(FareService fareService) {
        this.fareService = Objects.requireNonNull(fareService, "FareService cannot be null");
    }

    /**
     * Returns null if the captain is eligible for the ride, or a human-readable ineligibility reason.
     */
    public String ineligibilityReason(Captain captain, Ride ride, LocalDateTime now) {
        Objects.requireNonNull(captain, "Captain cannot be null");
        Objects.requireNonNull(ride, "Ride cannot be null");
        Objects.requireNonNull(now, "Current time cannot be null");

        if (captain.getStatus() == CaptainStatus.KYC_PENDING) {
            return "KYC pending";
        }
        if (captain.getStatus() == CaptainStatus.OFFLINE) {
            return "offline";
        }
        if (!captain.getStatus().canReceiveOffers()) {
            return "currently on a ride";
        }
        if (captain.getFreeSince() != null && captain.getFreeSince().isAfter(now)) {
            return "not free until " + captain.getFreeSince().toLocalTime();
        }
        VehicleType requestedType = ride.getRequest().getVehicleType();
        if (captain.getVehicle().getType() != requestedType) {
            return "vehicle type mismatch (" + captain.getVehicle().getType().getDisplayName() + ")";
        }
        Location pickup = ride.getRequest().getPickup();
        double distanceKm = captain.getLocation().distanceTo(pickup);
        if (!captain.getLocation().isWithinKm(pickup, MATCH_RADIUS_KM)) {
            return String.format(Locale.US, "too far (%.1f km at %s)",
                    distanceKm, captain.getLocation().getName());
        }
        if (ride.getRequest().getPaymentMethod() == PaymentMethod.CASH && captain.isBlockedForCash()) {
            return "blocked for cash rides (owes " + captain.getDuesOwed() + ")";
        }
        if (ride.hasExcludedCaptain(captain.getId())) {
            return "already rejected or cancelled this ride";
        }
        return null;
    }

    public List<Captain> findEligibleCaptains(Ride ride, List<Captain> allCaptains, LocalDateTime now) {
        Location pickup = ride.getRequest().getPickup();
        List<Captain> eligible = new ArrayList<>();
        for (Captain captain : allCaptains) {
            if (ineligibilityReason(captain, ride, now) == null) {
                eligible.add(captain);
            }
        }
        eligible.sort(Comparator
                .comparingDouble((Captain c) -> c.getLocation().distanceTo(pickup))
                .thenComparing(Captain::getId));
        return eligible;
    }

    public int countFreeCaptainsNear(Location pickup, VehicleType type, List<Captain> allCaptains, LocalDateTime now) {
        int count = 0;
        for (Captain c : allCaptains) {
            if (c.getStatus().canReceiveOffers()
                    && (c.getFreeSince() == null || !c.getFreeSince().isAfter(now))
                    && c.getVehicle().getType() == type
                    && c.getLocation().isWithinKm(pickup, MATCH_RADIUS_KM)) {
                count++;
            }
        }
        return count;
    }

    public Captain dispatch(Ride ride, List<Captain> allCaptains, LocalDateTime now)
            throws NoCaptainAvailableException, InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        Objects.requireNonNull(allCaptains, "Captains list cannot be null");
        Objects.requireNonNull(now, "Current time cannot be null");

        Location pickup = ride.getRequest().getPickup();
        Location drop = ride.getRequest().getDrop();
        double tripDistanceKm = pickup.distanceTo(drop);

        for (Captain captain : allCaptains) {
            String reason = ineligibilityReason(captain, ride, now);
            if (reason != null) {
                ride.addOfferLog("Skipped " + captain.getId() + " (" + captain.getName() + "): " + reason);
            }
        }

        List<Captain> candidates = findEligibleCaptains(ride, allCaptains, now);
        int rejections = 0;

        for (Captain candidate : candidates) {
            candidate.recordOfferReceived();
            if (tripDistanceKm > candidate.getMaxPreferredTripKm()) {
                rejections++;
                String rejectReason = String.format(Locale.US,
                        "trip %.1f km exceeds preferred %.1f km",
                        tripDistanceKm, candidate.getMaxPreferredTripKm());
                ride.recordCaptainRejection(candidate, now, rejectReason);
                if (rejections >= MAX_REJECTIONS) {
                    ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE,
                            CancellationReason.Party.SYSTEM,
                            com.ridehailing.model.common.Money.ZERO,
                            now);
                    throw new NoCaptainAvailableException(
                            "No captain accepted ride " + ride.getId() + " after " + MAX_REJECTIONS + " rejections");
                }
                continue;
            }

            long etaMinutes = fareService.estimateTravelMinutes(
                    candidate.getLocation(), pickup, candidate.getVehicle(), now);
            LocalDateTime eta = now.plusMinutes(etaMinutes);
            try {
                candidate.acceptRide(ride.getId(), now);
                ride.assignCaptain(candidate, now, eta);
                return candidate;
            } catch (CaptainBusyException ex) {
                ride.addOfferLog("Skipped " + candidate.getId() + ": " + ex.getMessage());
            }
        }

        ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE,
                CancellationReason.Party.SYSTEM,
                com.ridehailing.model.common.Money.ZERO,
                now);
        throw new NoCaptainAvailableException(
                "No eligible captain available for ride " + ride.getId()
                        + " (" + ride.getRequest().getVehicleType().getDisplayName()
                        + " at " + pickup.getName() + ")");
    }
}
