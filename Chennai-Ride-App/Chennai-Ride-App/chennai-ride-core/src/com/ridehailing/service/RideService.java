package com.ridehailing.service;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.exception.PaymentPendingException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.user.User;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.time.SimulatedClock;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Central ride orchestration service coordinating booking validation, matching, lifecycle execution,
 * cancellations, payments, earnings, and notifications (never checking concrete Notifier types).
 */
public class RideService {
    public static final double MIN_TRIP_KM = 0.5;
    public static final double MAX_TRIP_KM = 60.0;
    public static final double MAX_CUSTOMER_PICKUP_DISTANCE_KM = 1.0;
    public static final long FREE_CANCEL_MINUTES = 2;
    public static final long NO_SHOW_WAIT_MINUTES = 5;
    private static final Set<String> VALID_COUPONS = Set.of("FIRSTRIDE");

    private final CustomerService customerService;
    private final CaptainService captainService;
    private final FareService fareService;
    private final MatchingService matchingService;
    private final PaymentService paymentService;
    private final EarningsService earningsService;
    private final SimulatedClock clock;
    private final List<Notifier> notifiers;
    private final Random random;
    private final Map<String, Ride> rides = new LinkedHashMap<>();

    public RideService(CustomerService customerService, CaptainService captainService,
                       FareService fareService, MatchingService matchingService,
                       PaymentService paymentService, EarningsService earningsService,
                       SimulatedClock clock, List<Notifier> notifiers, Random random) {
        this.customerService = Objects.requireNonNull(customerService);
        this.captainService = Objects.requireNonNull(captainService);
        this.fareService = Objects.requireNonNull(fareService);
        this.matchingService = Objects.requireNonNull(matchingService);
        this.paymentService = Objects.requireNonNull(paymentService);
        this.earningsService = Objects.requireNonNull(earningsService);
        this.clock = Objects.requireNonNull(clock);
        this.notifiers = new ArrayList<>(Objects.requireNonNull(notifiers));
        this.random = Objects.requireNonNull(random);
    }

    public List<FareEstimate> estimateAllVehicles(Location pickup, Location drop) throws OutOfServiceAreaException {
        ServiceArea.validateLocations(pickup, drop);
        LocalDateTime now = clock.now();
        List<FareEstimate> estimates = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            int openNear = countOpenRequestsNear(pickup);
            int freeNear = matchingService.countFreeCaptainsNear(pickup, type, captainService.getAllCaptains(), now);
            estimates.add(fareService.estimateFare(pickup, drop, type, now, openNear, freeNear));
        }
        return estimates;
    }

    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers) throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, PaymentMethod.CASH, null);
    }

    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers, PaymentMethod paymentMethod)
            throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, paymentMethod, null);
    }

    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers,
                         PaymentMethod paymentMethod, String couponCode) throws RideHailingException {
        Objects.requireNonNull(customer, "Customer cannot be null");
        Objects.requireNonNull(pickup, "Pickup cannot be null");
        Objects.requireNonNull(drop, "Drop cannot be null");
        Objects.requireNonNull(vehicleType, "Vehicle type cannot be null");
        Objects.requireNonNull(paymentMethod, "Payment method cannot be null");

        // 1. Service area check
        ServiceArea.validateLocations(pickup, drop);

        // 2. Trip distance check
        double distanceKm = pickup.distanceTo(drop);
        if (distanceKm < MIN_TRIP_KM || distanceKm > MAX_TRIP_KM) {
            throw new InvalidBookingException(String.format(
                    "Trip distance %.2f km must be between %.1f km and %.1f km",
                    distanceKm, MIN_TRIP_KM, MAX_TRIP_KM));
        }

        // 3 & 4. Customer active or payment-pending ride check
        for (Ride existing : customer.getRideHistory()) {
            if (existing.getStatus().isActive()) {
                throw new ActiveRideExistsException(
                        "Customer " + customer.getId() + " already has an active ride: " + existing.getId());
            }
            if (existing.getStatus() == RideStatus.PAYMENT_PENDING) {
                throw new PaymentPendingException(
                        "Customer " + customer.getId() + " has an unpaid ride (" + existing.getId()
                                + ") in PAYMENT_PENDING");
            }
        }

        // 5. Seat capacity check
        if (!vehicleType.canCarry(passengers)) {
            throw new InvalidBookingException(vehicleType.getDisplayName() + " cannot carry "
                    + passengers + " passengers (max " + vehicleType.getSeatCapacity() + ")");
        }

        // 6. Customer location proximity to pickup
        if (!customer.getLocation().isWithinKm(pickup, MAX_CUSTOMER_PICKUP_DISTANCE_KM)) {
            throw new InvalidBookingException(String.format(
                    "Customer is %.2f km away from pickup %s (max %.1f km)",
                    customer.getLocation().distanceTo(pickup), pickup.getName(), MAX_CUSTOMER_PICKUP_DISTANCE_KM));
        }

        // 7. Coupon validation
        String normalizedCoupon = null;
        if (couponCode != null && !couponCode.isBlank()) {
            normalizedCoupon = couponCode.trim().toUpperCase();
            if (!VALID_COUPONS.contains(normalizedCoupon)) {
                throw new InvalidBookingException("Unknown coupon code: " + normalizedCoupon);
            }
            if (customer.hasUsedCoupon(normalizedCoupon)) {
                throw new InvalidBookingException(
                        "Coupon " + normalizedCoupon + " has already been used by " + customer.getId());
            }
        }

        LocalDateTime now = clock.now();
        int openNear = countOpenRequestsNear(pickup);
        int freeNear = matchingService.countFreeCaptainsNear(pickup, vehicleType, captainService.getAllCaptains(), now);
        FareEstimate estimate = fareService.estimateFare(pickup, drop, vehicleType, now, openNear, freeNear);

        RideRequest request = new RideRequest(customer, pickup, drop, vehicleType,
                passengers, paymentMethod, normalizedCoupon, now);
        Ride ride = new Ride(request, estimate.getSurgeMultiplier(), estimate, random);
        rides.put(ride.getId(), ride);
        customer.addRideToHistory(ride);

        notifyAll(customer, RideEvent.RIDE_REQUESTED,
                "Ride " + ride.getId() + " requested from " + pickup.getName() + " to " + drop.getName()
                        + " (est. " + estimate.getEstimatedTotal() + ")");
        return ride;
    }

    public Captain dispatchRide(Ride ride) throws NoCaptainAvailableException, InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        try {
            Captain assigned = matchingService.dispatch(ride, captainService.getAllCaptains(), clock.now());
            notifyAll(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ASSIGNED,
                    "Captain " + assigned.getName() + " (" + assigned.getVehicle() + ") assigned for "
                            + ride.getId() + ". ETA " + ride.getExpectedArrivalAt().toLocalTime());
            notifyAll(assigned, RideEvent.CAPTAIN_ASSIGNED,
                    "Assigned ride " + ride.getId() + " from " + ride.getRequest().getPickup().getName()
                            + " to " + ride.getRequest().getDrop().getName());
            return assigned;
        } catch (NoCaptainAvailableException ex) {
            notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                    "Ride " + ride.getId() + " cancelled: " + ex.getMessage());
            throw ex;
        }
    }

    public void captainArrives(Ride ride) throws InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        if (ride.getCaptain() == null) {
            throw new InvalidRideStatusException("Ride " + ride.getId() + " has no assigned captain");
        }
        ride.getCaptain().reachPickup(ride.getRequest().getPickup());
        ride.markArrived(clock.now());
        notifyAll(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ARRIVED,
                "Captain " + ride.getCaptain().getName() + " has arrived at "
                        + ride.getRequest().getPickup().getName());
    }

    public void startRide(Ride ride, String enteredOtp)
            throws InvalidRideStatusException, InvalidOtpException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        if (ride.getStatus() != RideStatus.CAPTAIN_ARRIVED || ride.getCaptain() == null) {
            throw new InvalidRideStatusException(
                    "Cannot start ride " + ride.getId() + " in status " + ride.getStatus());
        }
        long tripMinutes = fareService.estimateTravelMinutes(
                ride.getRequest().getPickup(),
                ride.getRequest().getDrop(),
                ride.getCaptain().getVehicle(),
                clock.now());
        try {
            ride.start(enteredOtp, clock.now(), tripMinutes);
            notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_STARTED,
                    "Ride " + ride.getId() + " started towards " + ride.getCurrentDrop().getName());
            notifyAll(ride.getCaptain(), RideEvent.RIDE_STARTED,
                    "Trip started for " + ride.getId());
        } catch (InvalidOtpException ex) {
            if (ride.getStatus() == RideStatus.CANCELLED && ride.getCaptain() != null) {
                ride.getCaptain().releaseFromCancelledRide(ride.getRequest().getPickup(), clock.now());
                notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                        "Ride " + ride.getId() + " auto-cancelled due to 3 invalid OTP attempts");
                notifyAll(ride.getCaptain(), RideEvent.RIDE_CANCELLED,
                        "Ride " + ride.getId() + " cancelled (OTP failed)");
            }
            throw ex;
        }
    }

    public void changeDestination(Ride ride, Location newDrop)
            throws OutOfServiceAreaException, InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        Objects.requireNonNull(newDrop, "New destination cannot be null");
        if (ride.getStatus() != RideStatus.IN_PROGRESS || ride.getCaptain() == null) {
            throw new InvalidRideStatusException(
                    "Cannot change destination for ride " + ride.getId() + " in status " + ride.getStatus());
        }
        if (!ServiceArea.isInside(newDrop)) {
            throw new OutOfServiceAreaException(
                    "New destination '" + newDrop.getName() + "' is outside Chennai Metro service area");
        }
        long newLegMinutes = fareService.estimateTravelMinutes(
                ride.getCurrentPosition(), newDrop, ride.getCaptain().getVehicle(), clock.now());
        ride.changeDestination(newDrop, clock.now(), newLegMinutes);
        notifyAll(ride.getRequest().getCustomer(), RideEvent.DESTINATION_CHANGED,
                "Destination for " + ride.getId() + " updated to " + newDrop.getName());
        notifyAll(ride.getCaptain(), RideEvent.DESTINATION_CHANGED,
                "Route updated for " + ride.getId() + ": new drop " + newDrop.getName());
    }

    public Payable endRideEarly(Ride ride) throws RideHailingException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        ride.endEarly(clock.now());
        notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_ENDED_EARLY,
                "Ride " + ride.getId() + " ended early at " + ride.getCurrentDrop().getName());
        return finalizeAndPay(ride, ride.getRequest().getPaymentMethod());
    }

    public Payable completeRide(Ride ride) throws RideHailingException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        return completeRide(ride, ride.getRequest().getPaymentMethod());
    }

    public Payable completeRide(Ride ride, PaymentMethod paymentMethod) throws RideHailingException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        Objects.requireNonNull(paymentMethod, "Payment method cannot be null");
        if (ride.getStatus() == RideStatus.IN_PROGRESS && !ride.isDestinationReached()) {
            ride.reachDestination(clock.now());
        }
        return finalizeAndPay(ride, paymentMethod);
    }

    public Payable retryPayment(Ride ride, PaymentMethod method) throws RideHailingException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        Objects.requireNonNull(method, "Payment method cannot be null");
        if (ride.getStatus() != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException(
                    "Retry payment is only allowed in PAYMENT_PENDING, current status: " + ride.getStatus());
        }
        return finalizeAndPay(ride, method);
    }

    private Payable finalizeAndPay(Ride ride, PaymentMethod method) throws RideHailingException {
        Customer customer = ride.getRequest().getCustomer();
        Captain captain = ride.getCaptain();
        LocalDateTime now = clock.now();

        if (ride.getReceipt() == null) {
            List<OutstandingFee> fees = customer.consumeOutstandingFees();
            FareReceipt receipt = fareService.buildReceipt(ride, fees);
            ride.attachReceipt(receipt);
            if (receipt.getCouponCode() != null) {
                customer.markCouponUsed(receipt.getCouponCode());
            }
        }

        // Release captain upon reaching destination so pending payment doesn't lock the driver
        if (captain.getStatus() == com.ridehailing.model.user.CaptainStatus.ON_RIDE) {
            captain.finishRide(ride.getCurrentDrop(), now);
        }
        customer.updateLocation(ride.getCurrentDrop());

        try {
            Payable payable = paymentService.processPayment(ride, method);
            if (payable.status() == PaymentStatus.FAILED) {
                ride.markPaymentPending(now, "Payment failed: " + payable.resultMessage());
                notifyAll(customer, RideEvent.PAYMENT_FAILED,
                        "Payment failed for " + ride.getId() + ": " + payable.resultMessage());
                return payable;
            }
            ride.complete(method, now);
            earningsService.recordPayment(ride.getReceipt(), captain, method, now.toLocalDate());
            notifyAll(customer, RideEvent.PAYMENT_SUCCESS,
                    payable.resultMessage());
            notifyAll(customer, RideEvent.RIDE_COMPLETED,
                    "Ride " + ride.getId() + " completed. Total paid: " + ride.getReceipt().getTotal());
            notifyAll(captain, RideEvent.RIDE_COMPLETED,
                    "Ride " + ride.getId() + " completed (" + method.getDisplayName() + ")");
            return payable;
        } catch (RideHailingException ex) {
            if (ride.getStatus() == RideStatus.IN_PROGRESS) {
                ride.markPaymentPending(now, "Payment failed: " + ex.getMessage());
            }
            notifyAll(customer, RideEvent.PAYMENT_FAILED,
                    "Payment failed for " + ride.getId() + ": " + ex.getMessage());
            throw ex;
        }
    }

    public Money cancelByCustomer(Ride ride) throws InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        LocalDateTime now = clock.now();
        if (!ride.getStatus().canBeCancelled()) {
            throw new InvalidRideStatusException(
                    "Ride " + ride.getId() + " cannot be cancelled in status " + ride.getStatus());
        }

        Money fee = Money.ZERO;
        Captain assignedCaptain = ride.getCaptain();
        if (ride.getStatus() == RideStatus.CAPTAIN_ARRIVED) {
            fee = ride.getRequest().getVehicleType().getLateCancelFee();
        } else if (ride.getStatus() == RideStatus.CAPTAIN_ASSIGNED) {
            long minsSinceAssigned = Duration.between(ride.getAssignedAt(), now).toMinutes();
            if (minsSinceAssigned > FREE_CANCEL_MINUTES) {
                fee = ride.getRequest().getVehicleType().getLateCancelFee();
            }
        }

        ride.cancel(CancellationReason.CUSTOMER_CHANGED_PLANS, CancellationReason.Party.CUSTOMER, fee, now);
        if (!fee.isZero() && assignedCaptain != null) {
            ride.getRequest().getCustomer().addOutstandingFee(new OutstandingFee(
                    fee, assignedCaptain, ride.getId(), CancellationReason.CUSTOMER_CHANGED_PLANS, now));
        }
        if (assignedCaptain != null && assignedCaptain.getStatus() == com.ridehailing.model.user.CaptainStatus.ON_RIDE) {
            assignedCaptain.releaseFromCancelledRide(assignedCaptain.getLocation(), now);
            notifyAll(assignedCaptain, RideEvent.RIDE_CANCELLED,
                    "Ride " + ride.getId() + " cancelled by customer (fee " + fee + ")");
        }
        notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled. Fee: " + fee);
        return fee;
    }

    public Money cancelNoShow(Ride ride) throws InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        LocalDateTime now = clock.now();
        if (ride.getStatus() != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException(
                    "No-show cancellation requires CAPTAIN_ARRIVED status, current: " + ride.getStatus());
        }
        long waited = Duration.between(ride.getArrivedAt(), now).toMinutes();
        if (waited < NO_SHOW_WAIT_MINUTES) {
            throw new InvalidRideStatusException(
                    "Captain must wait at least " + NO_SHOW_WAIT_MINUTES + " minutes before no-show cancel (waited "
                            + waited + " min)");
        }
        Captain assignedCaptain = ride.getCaptain();
        Money fee = ride.getRequest().getVehicleType().getNoShowFee();
        ride.cancel(CancellationReason.CUSTOMER_NO_SHOW, CancellationReason.Party.CAPTAIN, fee, now);
        ride.getRequest().getCustomer().addOutstandingFee(new OutstandingFee(
                fee, assignedCaptain, ride.getId(), CancellationReason.CUSTOMER_NO_SHOW, now));
        assignedCaptain.releaseFromCancelledRide(ride.getRequest().getPickup(), now);

        notifyAll(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled due to no-show. Fee " + fee + " added to next ride.");
        notifyAll(assignedCaptain, RideEvent.RIDE_CANCELLED,
                "Customer no-show confirmed for " + ride.getId() + " (fee " + fee + ")");
        return fee;
    }

    public void cancelByCaptainAndReassign(Ride ride)
            throws InvalidRideStatusException, NoCaptainAvailableException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        Captain previous = ride.getCaptain();
        if (previous == null) {
            throw new InvalidRideStatusException("Ride " + ride.getId() + " has no assigned captain");
        }
        LocalDateTime now = clock.now();
        ride.reopenAfterCaptainCancellation(previous, now);
        previous.releaseFromCancelledRide(previous.getLocation(), now);
        dispatchRide(ride);
    }

    public Ride findById(String rideId) {
        Objects.requireNonNull(rideId, "Ride ID cannot be null");
        Ride ride = rides.get(rideId);
        if (ride == null) {
            throw new IllegalArgumentException("Ride not found: " + rideId);
        }
        return ride;
    }

    public List<Ride> getAllRides() {
        return Collections.unmodifiableList(new ArrayList<>(rides.values()));
    }

    private int countOpenRequestsNear(Location pickup) {
        int count = 0;
        for (Ride r : rides.values()) {
            if (r.getStatus() == RideStatus.REQUESTED
                    && r.getRequest().getPickup().isWithinKm(pickup, MatchingService.MATCH_RADIUS_KM)) {
                count++;
            }
        }
        return count;
    }

    private void notifyAll(User recipient, RideEvent event, String message) {
        for (Notifier notifier : notifiers) {
            if (notifier.handles(event)) {
                notifier.notify(recipient, event, message);
            }
        }
    }
}
