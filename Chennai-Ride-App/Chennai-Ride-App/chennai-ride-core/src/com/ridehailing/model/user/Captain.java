package com.ridehailing.model.user;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.Vehicle;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Captain (driver) entity. Demonstrates composition via a final Vehicle reference
 * and overloaded constructor chaining with {@code this(...)}.
 */
public class Captain extends User {
    public static final Money CASH_DUES_LIMIT = Money.of(500);
    public static final double DEFAULT_MAX_TRIP_KM = 60.0;
    private static int nextId = 2001;

    private final Vehicle vehicle;
    private CaptainStatus status;
    private final double maxPreferredTripKm;
    private Money duesOwed;
    private LocalDateTime freeSince;
    private int offersReceived;
    private int offersAccepted;

    public Captain(String name, String phone, Vehicle vehicle) {
        this(name, phone, vehicle, DEFAULT_MAX_TRIP_KM);
    }

    public Captain(String name, String phone, Vehicle vehicle, double maxPreferredTripKm) {
        this(name, phone, vehicle, maxPreferredTripKm, 0, 0, Money.ZERO);
    }

    public Captain(String name, String phone, Vehicle vehicle, double maxPreferredTripKm,
                   int pastRatingCount, int pastRatingTotal, Money openingDues) {
        super(generateId(), name, phone, ChennaiPlaces.CHENNAI_CENTRAL);
        this.vehicle = Objects.requireNonNull(vehicle, "Captain must have a vehicle");
        if (maxPreferredTripKm <= 0 || maxPreferredTripKm > 60.0) {
            throw new IllegalArgumentException(
                    "Max preferred trip distance must be between 0 and 60 km: " + maxPreferredTripKm);
        }
        this.maxPreferredTripKm = maxPreferredTripKm;
        this.duesOwed = Objects.requireNonNull(openingDues, "Opening dues cannot be null");
        this.status = CaptainStatus.KYC_PENDING;
        this.freeSince = null;
        this.offersReceived = 0;
        this.offersAccepted = 0;
        if (pastRatingCount > 0 || pastRatingTotal > 0) {
            seedPastRatings(pastRatingCount, pastRatingTotal);
        }
    }

    private static synchronized String generateId() {
        return "CAP-" + (nextId++);
    }

    @Override
    public String getRole() {
        return "CAPTAIN";
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public CaptainStatus getStatus() {
        return status;
    }

    public double getMaxPreferredTripKm() {
        return maxPreferredTripKm;
    }

    public Money getDuesOwed() {
        return duesOwed;
    }

    public LocalDateTime getFreeSince() {
        return freeSince;
    }

    public int getOffersReceived() {
        return offersReceived;
    }

    public int getOffersAccepted() {
        return offersAccepted;
    }

    public double getAcceptanceRate() {
        if (offersReceived == 0) {
            return 0.0;
        }
        return (offersAccepted * 100.0) / offersReceived;
    }

    public boolean isFlagged() {
        return getRatingCount() >= 5 && getAverageRating() < 4.0;
    }

    public boolean isBlockedForCash() {
        return duesOwed.isGreaterThan(CASH_DUES_LIMIT);
    }

    public void verifyKyc() {
        if (this.status != CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException(
                    "KYC can only be verified when KYC_PENDING, current status: " + status);
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void goOnline(Location location, LocalDateTime time) throws CaptainNotEligibleException {
        Objects.requireNonNull(location, "Location cannot be null");
        Objects.requireNonNull(time, "Time cannot be null");
        if (this.status != CaptainStatus.OFFLINE) {
            throw new CaptainNotEligibleException(
                    "Captain " + getId() + " cannot go online from status " + status);
        }
        moveTo(location);
        this.status = CaptainStatus.AVAILABLE;
        if (this.freeSince == null || time.isAfter(this.freeSince)) {
            this.freeSince = time;
        }
    }

    public void goOffline() throws CaptainBusyException {
        if (this.status == CaptainStatus.ON_RIDE) {
            throw new CaptainBusyException(
                    "Captain " + getId() + " cannot go offline while ON_RIDE");
        }
        if (this.status == CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("Captain " + getId() + " has pending KYC");
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void recordOfferReceived() {
        this.offersReceived++;
    }

    public void acceptRide(String rideId, LocalDateTime time) throws CaptainBusyException {
        Objects.requireNonNull(rideId, "Ride ID cannot be null");
        Objects.requireNonNull(time, "Acceptance time cannot be null");
        if (this.status != CaptainStatus.AVAILABLE) {
            throw new CaptainBusyException(
                    "Captain " + getId() + " cannot accept ride " + rideId + " in status " + status);
        }
        this.offersAccepted++;
        this.status = CaptainStatus.ON_RIDE;
    }

    public void reachPickup(Location pickupLocation) {
        if (this.status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException(
                    "Captain " + getId() + " must be ON_RIDE to reach pickup, current status: " + status);
        }
        moveTo(pickupLocation);
    }

    public void finishRide(Location dropLocation, LocalDateTime dropTime) {
        Objects.requireNonNull(dropLocation, "Drop location cannot be null");
        Objects.requireNonNull(dropTime, "Drop time cannot be null");
        if (this.status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException(
                    "Captain " + getId() + " must be ON_RIDE to finish ride, current status: " + status);
        }
        moveTo(dropLocation);
        this.status = CaptainStatus.AVAILABLE;
        this.freeSince = dropTime;
    }

    /**
     * Releases a captain back to AVAILABLE when a ride is cancelled before trip completion.
     */
    public void releaseFromCancelledRide(Location currentLocation, LocalDateTime at) {
        Objects.requireNonNull(currentLocation, "Location cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");
        if (this.status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain " + getId() + " is not ON_RIDE");
        }
        moveTo(currentLocation);
        this.status = CaptainStatus.AVAILABLE;
        if (this.freeSince == null || at.isAfter(this.freeSince)) {
            this.freeSince = at;
        }
    }

    public void addDues(Money amount) {
        Objects.requireNonNull(amount, "Dues amount cannot be null");
        this.duesOwed = this.duesOwed.plus(amount);
    }

    public Money settleDues() {
        Money settled = this.duesOwed;
        this.duesOwed = Money.ZERO;
        return settled;
    }

    public Money settleDues(Money amount) {
        Objects.requireNonNull(amount, "Settlement amount cannot be null");
        if (amount.isZero() || amount.isGreaterThan(this.duesOwed)) {
            throw new IllegalArgumentException(
                    "Settlement amount " + amount + " must be positive and at most dues owed " + duesOwed);
        }
        this.duesOwed = this.duesOwed.minus(amount);
        return this.duesOwed;
    }
}
