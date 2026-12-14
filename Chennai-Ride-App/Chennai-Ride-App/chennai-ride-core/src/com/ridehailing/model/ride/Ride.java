package com.ridehailing.model.ride;

import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Core Ride aggregate managing strict lifecycle state transitions, route legs, OTP checks,
 * timeline audit entries, and final receipt/payment state. No setStatus() method exists.
 */
public class Ride {
    public static final int MAX_OTP_ATTEMPTS = 3;
    public static final double ARRIVAL_RADIUS_METERS = 100.0;
    private static int nextId = 5001;

    private final String id;
    private final RideRequest request;
    private final String otp;
    private final double lockedSurgeMultiplier;
    private final FareEstimate fareEstimate;

    private RideStatus status;
    private Captain captain;
    private final Set<String> excludedCaptainIds;
    private final List<TimelineEntry> timeline;
    private final List<String> offerLog;

    private LocalDateTime assignedAt;
    private LocalDateTime expectedArrivalAt;
    private LocalDateTime arrivedAt;
    private LocalDateTime startedAt;
    private LocalDateTime expectedDropAt;
    private LocalDateTime completedAt;

    private Location legStartPosition;
    private Location currentPosition;
    private Location currentDrop;
    private LocalDateTime legStartTime;
    private double accumulatedDistanceKm;
    private long accumulatedMinutes;
    private boolean destinationChanged;
    private boolean destinationReached;
    private long waitingMinutes;
    private int wrongOtpAttempts;

    private FareReceipt receipt;
    private PaymentMethod paymentMethodUsed;
    private CancellationReason cancellationReason;
    private Money cancellationFee;
    private boolean customerRatedCaptain;
    private boolean captainRatedCustomer;

    public Ride(RideRequest request, double lockedSurgeMultiplier, FareEstimate fareEstimate, Random random) {
        this.id = generateId();
        this.request = Objects.requireNonNull(request, "RideRequest cannot be null");
        if (lockedSurgeMultiplier < 1.0) {
            throw new IllegalArgumentException("Surge multiplier must be >= 1.0");
        }
        this.lockedSurgeMultiplier = lockedSurgeMultiplier;
        this.fareEstimate = Objects.requireNonNull(fareEstimate, "FareEstimate cannot be null");
        Objects.requireNonNull(random, "Random generator cannot be null");
        this.otp = String.format("%04d", 1000 + random.nextInt(9000));

        this.status = RideStatus.REQUESTED;
        this.excludedCaptainIds = new HashSet<>();
        this.timeline = new ArrayList<>();
        this.offerLog = new ArrayList<>();
        this.currentPosition = request.getPickup();
        this.legStartPosition = request.getPickup();
        this.currentDrop = request.getDrop();
        this.cancellationFee = Money.ZERO;

        addTimeline(request.getRequestedAt(), RideStatus.REQUESTED,
                "Ride requested " + request.getPickup().getName() + " -> " + request.getDrop().getName()
                        + " (" + request.getVehicleType().getDisplayName() + ", surge "
                        + String.format("%.1fx", lockedSurgeMultiplier) + ")");
    }

    private static synchronized String generateId() {
        return "RIDE-" + (nextId++);
    }

    private void addTimeline(LocalDateTime time, RideStatus entryStatus, String note) {
        timeline.add(new TimelineEntry(time, entryStatus, note));
    }

    public void addOfferLog(String entry) {
        if (entry != null && !entry.isBlank()) {
            offerLog.add(entry);
        }
    }

    public List<String> getOfferLog() {
        return Collections.unmodifiableList(offerLog);
    }

    public String getId() {
        return id;
    }

    public RideRequest getRequest() {
        return request;
    }

    public double getLockedSurgeMultiplier() {
        return lockedSurgeMultiplier;
    }

    public FareEstimate getFareEstimate() {
        return fareEstimate;
    }

    public RideStatus getStatus() {
        return status;
    }

    public Captain getCaptain() {
        return captain;
    }

    public Location getCurrentDrop() {
        return currentDrop;
    }

    public Location getCurrentPosition() {
        return currentPosition;
    }

    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }

    public LocalDateTime getExpectedArrivalAt() {
        return expectedArrivalAt;
    }

    public LocalDateTime getArrivedAt() {
        return arrivedAt;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getExpectedDropAt() {
        return expectedDropAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public long getWaitingMinutes() {
        return waitingMinutes;
    }

    public int getWrongOtpAttempts() {
        return wrongOtpAttempts;
    }

    public boolean isDestinationChanged() {
        return destinationChanged;
    }

    public boolean isDestinationReached() {
        return destinationReached;
    }

    public FareReceipt getReceipt() {
        return receipt;
    }

    public PaymentMethod getPaymentMethodUsed() {
        return paymentMethodUsed;
    }

    public CancellationReason getCancellationReason() {
        return cancellationReason;
    }

    public Money getCancellationFee() {
        return cancellationFee;
    }

    public boolean isCustomerRatedCaptain() {
        return customerRatedCaptain;
    }

    public boolean isCaptainRatedCustomer() {
        return captainRatedCustomer;
    }

    public boolean hasExcludedCaptain(String captainId) {
        return excludedCaptainIds.contains(captainId);
    }

    public Set<String> getExcludedCaptainIds() {
        return Collections.unmodifiableSet(excludedCaptainIds);
    }

    public List<TimelineEntry> getTimeline() {
        return Collections.unmodifiableList(timeline);
    }

    public String timelineAsText() {
        StringBuilder sb = new StringBuilder();
        for (TimelineEntry entry : timeline) {
            sb.append("  ").append(entry).append(System.lineSeparator());
        }
        return sb.toString();
    }

    public String revealOtpTo(Customer requester) {
        if (!request.getCustomer().equals(requester)) {
            throw new IllegalArgumentException(
                    "Security error: Customer " + (requester == null ? "null" : requester.getId())
                            + " is not authorized to view OTP for " + id);
        }
        return otp;
    }

    public void recordCaptainRejection(Captain rejectedCaptain, LocalDateTime at, String reason) {
        Objects.requireNonNull(rejectedCaptain, "Captain cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");
        excludedCaptainIds.add(rejectedCaptain.getId());
        String msg = "Offer rejected by " + rejectedCaptain.getId() + " (" + rejectedCaptain.getName() + "): " + reason;
        offerLog.add(msg);
        addTimeline(at, this.status, msg);
    }

    public void assignCaptain(Captain assignedCaptain, LocalDateTime at, LocalDateTime eta)
            throws InvalidRideStatusException {
        Objects.requireNonNull(assignedCaptain, "Captain cannot be null");
        Objects.requireNonNull(at, "Assignment time cannot be null");
        Objects.requireNonNull(eta, "ETA cannot be null");
        if (this.status != RideStatus.REQUESTED) {
            throw new InvalidRideStatusException(
                    "Cannot assign captain to ride " + id + " in status " + status);
        }
        if (assignedCaptain.getVehicle().getType() != request.getVehicleType()) {
            throw new IllegalArgumentException("Captain vehicle type " + assignedCaptain.getVehicle().getType()
                    + " does not match requested " + request.getVehicleType());
        }
        this.captain = assignedCaptain;
        this.assignedAt = at;
        this.expectedArrivalAt = eta;
        this.status = RideStatus.CAPTAIN_ASSIGNED;
        String msg = "Captain " + assignedCaptain.getId() + " (" + assignedCaptain.getName()
                + ", " + assignedCaptain.getVehicle().getRegistrationNumber() + ") assigned; ETA " + eta.toLocalTime();
        offerLog.add("Offer accepted by " + assignedCaptain.getId() + " (" + assignedCaptain.getName() + ")");
        addTimeline(at, RideStatus.CAPTAIN_ASSIGNED, msg);
    }

    public void reopenAfterCaptainCancellation(Captain cancelledCaptain, LocalDateTime at)
            throws InvalidRideStatusException {
        Objects.requireNonNull(cancelledCaptain, "Captain cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");
        if (this.status != RideStatus.CAPTAIN_ASSIGNED && this.status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException(
                    "Captain cannot cancel ride " + id + " in status " + status);
        }
        excludedCaptainIds.add(cancelledCaptain.getId());
        this.captain = null;
        this.assignedAt = null;
        this.expectedArrivalAt = null;
        this.arrivedAt = null;
        this.status = RideStatus.REQUESTED;
        addTimeline(at, RideStatus.REQUESTED,
                "Captain " + cancelledCaptain.getId() + " cancelled; ride returned to matching");
    }

    public void markArrived(LocalDateTime at) throws InvalidRideStatusException {
        Objects.requireNonNull(at, "Arrival time cannot be null");
        if (this.status != RideStatus.CAPTAIN_ASSIGNED) {
            throw new InvalidRideStatusException(
                    "Cannot mark arrived for ride " + id + " in status " + status);
        }
        if (at.isBefore(expectedArrivalAt)) {
            throw new InvalidRideStatusException(
                    "Captain cannot arrive at " + at.toLocalTime() + " before ETA " + expectedArrivalAt.toLocalTime());
        }
        if (!captain.getLocation().isWithinMeters(request.getPickup(), ARRIVAL_RADIUS_METERS)) {
            throw new InvalidRideStatusException(
                    "Captain must be within 100 m of pickup to mark arrived");
        }
        this.arrivedAt = at;
        this.currentPosition = request.getPickup();
        this.status = RideStatus.CAPTAIN_ARRIVED;
        addTimeline(at, RideStatus.CAPTAIN_ARRIVED,
                "Captain " + captain.getId() + " arrived at " + request.getPickup().getName());
    }

    public void start(String enteredOtp, LocalDateTime at, long estimatedRideMinutes)
            throws InvalidRideStatusException, InvalidOtpException {
        Objects.requireNonNull(at, "Start time cannot be null");
        if (this.status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException(
                    "Cannot start ride " + id + " in status " + status);
        }
        if (!this.otp.equals(enteredOtp)) {
            this.wrongOtpAttempts++;
            int left = Math.max(0, MAX_OTP_ATTEMPTS - this.wrongOtpAttempts);
            if (left == 0) {
                this.cancellationReason = CancellationReason.OTP_FAILED;
                this.cancellationFee = Money.ZERO;
                this.status = RideStatus.CANCELLED;
                addTimeline(at, RideStatus.CANCELLED,
                        "Auto-cancelled after 3 failed OTP attempts (no fee)");
                throw new InvalidOtpException(0,
                        "Invalid OTP (3rd wrong attempt). Ride " + id + " automatically cancelled.");
            }
            addTimeline(at, RideStatus.CAPTAIN_ARRIVED,
                    "Wrong OTP entered (" + wrongOtpAttempts + "/3); attempts left: " + left);
            throw new InvalidOtpException(left,
                    "Invalid OTP for ride " + id + ". Attempts left: " + left);
        }

        if (estimatedRideMinutes < 1) {
            throw new IllegalArgumentException("Estimated ride minutes must be at least 1");
        }
        this.startedAt = at;
        this.waitingMinutes = Math.max(0L, Duration.between(arrivedAt, at).toMinutes());
        this.legStartPosition = request.getPickup();
        this.currentPosition = request.getPickup();
        this.currentDrop = request.getDrop();
        this.legStartTime = at;
        this.expectedDropAt = at.plusMinutes(estimatedRideMinutes);
        this.status = RideStatus.IN_PROGRESS;
        addTimeline(at, RideStatus.IN_PROGRESS,
                "OTP verified; trip started towards " + currentDrop.getName()
                        + " (ETA " + expectedDropAt.toLocalTime() + ", wait " + waitingMinutes + " min)");
    }

    public void changeDestination(Location newDrop, LocalDateTime at, long newLegMinutes)
            throws InvalidRideStatusException {
        Objects.requireNonNull(newDrop, "New destination cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");
        if (this.status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException(
                    "Cannot change destination for ride " + id + " in status " + status);
        }
        if (this.destinationChanged) {
            throw new InvalidRideStatusException(
                    "Destination can only be changed once per ride for " + id);
        }
        if (this.destinationReached) {
            throw new InvalidRideStatusException("Ride " + id + " has already reached its destination");
        }
        if (at.isBefore(legStartTime)) {
            throw new InvalidRideStatusException("Destination change time cannot precede trip start");
        }
        if (newLegMinutes < 1) {
            throw new IllegalArgumentException("Remaining leg minutes must be at least 1");
        }

        double totalLegMins = Math.max(1.0, Duration.between(legStartTime, expectedDropAt).toMinutes());
        double elapsedMins = Math.max(0.0, Duration.between(legStartTime, at).toMinutes());
        double fraction = Math.min(1.0, Math.max(0.1, elapsedMins / totalLegMins));

        Location pivot = legStartPosition.pointTowards(currentDrop, fraction,
                "En-route Point (" + legStartPosition.getName() + "->" + currentDrop.getName() + ")");
        double coveredKm = legStartPosition.distanceTo(pivot);
        long coveredMins = Math.max(1L, Math.round(elapsedMins));

        this.accumulatedDistanceKm += coveredKm;
        this.accumulatedMinutes += coveredMins;
        this.legStartPosition = pivot;
        this.currentPosition = pivot;
        this.currentDrop = newDrop;
        this.legStartTime = at;
        this.expectedDropAt = at.plusMinutes(newLegMinutes);
        this.destinationChanged = true;

        addTimeline(at, RideStatus.IN_PROGRESS,
                String.format("Destination changed to %s from %s (covered %.2f km so far)",
                        newDrop.getName(), pivot.getName(), accumulatedDistanceKm));
    }

    public void endEarly(LocalDateTime at) throws InvalidRideStatusException {
        Objects.requireNonNull(at, "End-early time cannot be null");
        if (this.status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException(
                    "Cannot end ride early for " + id + " in status " + status);
        }
        if (this.destinationReached) {
            throw new InvalidRideStatusException("Ride " + id + " has already ended");
        }
        if (at.isBefore(legStartTime)) {
            throw new InvalidRideStatusException("End time cannot precede leg start time");
        }

        double totalLegMins = Math.max(1.0, Duration.between(legStartTime, expectedDropAt).toMinutes());
        double elapsedMins = Math.max(0.0, Duration.between(legStartTime, at).toMinutes());
        double fraction = Math.min(1.0, Math.max(0.1, elapsedMins / totalLegMins));

        Location stopPoint = legStartPosition.pointTowards(currentDrop, fraction,
                "Early Drop near " + currentDrop.getName());
        double coveredKm = legStartPosition.distanceTo(stopPoint);
        long coveredMins = Math.max(1L, Math.round(elapsedMins));

        this.accumulatedDistanceKm += coveredKm;
        this.accumulatedMinutes += coveredMins;
        this.currentPosition = stopPoint;
        this.currentDrop = stopPoint;
        this.expectedDropAt = at;
        this.destinationReached = true;

        addTimeline(at, RideStatus.IN_PROGRESS,
                String.format("Trip ended early at %s (total %.2f km, %d min)",
                        stopPoint.getName(), accumulatedDistanceKm, accumulatedMinutes));
    }

    public void reachDestination(LocalDateTime at) throws InvalidRideStatusException {
        Objects.requireNonNull(at, "Arrival time at drop cannot be null");
        if (this.status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException(
                    "Cannot reach destination for ride " + id + " in status " + status);
        }
        if (this.destinationReached) {
            return;
        }
        if (at.isBefore(expectedDropAt)) {
            throw new InvalidRideStatusException(
                    "Cannot reach destination at " + at.toLocalTime()
                            + " before expected drop time " + expectedDropAt.toLocalTime());
        }
        double finalLegKm = legStartPosition.distanceTo(currentDrop);
        long finalLegMins = Math.max(1L, Duration.between(legStartTime, at).toMinutes());
        this.accumulatedDistanceKm += finalLegKm;
        this.accumulatedMinutes += finalLegMins;
        this.currentPosition = currentDrop;
        this.destinationReached = true;

        addTimeline(at, RideStatus.IN_PROGRESS,
                String.format("Reached destination %s (total %.2f km, %d min)",
                        currentDrop.getName(), accumulatedDistanceKm, accumulatedMinutes));
    }

    public double actualDistanceKm() {
        if (destinationReached) {
            return accumulatedDistanceKm;
        }
        return accumulatedDistanceKm + legStartPosition.distanceTo(currentDrop);
    }

    public long actualMinutes() {
        if (destinationReached) {
            return Math.max(1L, accumulatedMinutes);
        }
        if (legStartTime != null && expectedDropAt != null) {
            return Math.max(1L, accumulatedMinutes + Duration.between(legStartTime, expectedDropAt).toMinutes());
        }
        return fareEstimate.getEstimatedMinutes();
    }

    public void attachReceipt(FareReceipt receipt) {
        Objects.requireNonNull(receipt, "Receipt cannot be null");
        if (this.receipt != null) {
            throw new IllegalStateException("Receipt already attached to ride " + id);
        }
        this.receipt = receipt;
    }

    public void markPaymentPending(LocalDateTime at, String reason) throws InvalidRideStatusException {
        Objects.requireNonNull(at, "Time cannot be null");
        if (this.status != RideStatus.IN_PROGRESS && this.status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException(
                    "Cannot mark payment pending for ride " + id + " in status " + status);
        }
        this.status = RideStatus.PAYMENT_PENDING;
        addTimeline(at, RideStatus.PAYMENT_PENDING, reason);
    }

    public void complete(PaymentMethod method, LocalDateTime at) throws InvalidRideStatusException {
        Objects.requireNonNull(method, "Payment method cannot be null");
        Objects.requireNonNull(at, "Completion time cannot be null");
        if (this.status != RideStatus.IN_PROGRESS && this.status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException(
                    "Cannot complete ride " + id + " in status " + status);
        }
        if (this.receipt == null) {
            throw new IllegalStateException("Cannot complete ride " + id + " without a FareReceipt");
        }
        this.paymentMethodUsed = method;
        this.completedAt = at;
        this.status = RideStatus.COMPLETED;
        addTimeline(at, RideStatus.COMPLETED,
                "Paid " + receipt.getTotal() + " via " + method.getDisplayName() + "; ride completed");
    }

    public void cancel(CancellationReason reason, CancellationReason.Party party, Money fee, LocalDateTime at)
            throws InvalidRideStatusException {
        Objects.requireNonNull(reason, "Cancellation reason cannot be null");
        Objects.requireNonNull(party, "Cancelling party cannot be null");
        Objects.requireNonNull(fee, "Cancellation fee cannot be null");
        Objects.requireNonNull(at, "Cancellation time cannot be null");
        if (!this.status.canBeCancelled()) {
            throw new InvalidRideStatusException(
                    "Ride " + id + " cannot be cancelled in status " + status);
        }
        if (!reason.isAllowedFor(party)) {
            throw new IllegalArgumentException(
                    "Party " + party + " cannot cancel with reason " + reason);
        }
        this.cancellationReason = reason;
        this.cancellationFee = fee;
        this.status = RideStatus.CANCELLED;
        addTimeline(at, RideStatus.CANCELLED,
                "Cancelled (" + reason.getDescription() + "), fee " + fee);
    }

    public void markCustomerRatedCaptain() throws InvalidRideStatusException {
        if (this.status != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Only COMPLETED rides can be rated (status: " + status + ")");
        }
        if (this.customerRatedCaptain) {
            throw new InvalidRideStatusException("Customer has already rated captain for ride " + id);
        }
        this.customerRatedCaptain = true;
    }

    public void markCaptainRatedCustomer() throws InvalidRideStatusException {
        if (this.status != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Only COMPLETED rides can be rated (status: " + status + ")");
        }
        if (this.captainRatedCustomer) {
            throw new InvalidRideStatusException("Captain has already rated customer for ride " + id);
        }
        this.captainRatedCustomer = true;
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Ride other)) return false;
        return this.id.equals(other.id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("%s [%s -> %s | %s | %s]",
                id, request.getPickup().getName(), currentDrop.getName(),
                request.getVehicleType().getDisplayName(), status.name());
    }
}
