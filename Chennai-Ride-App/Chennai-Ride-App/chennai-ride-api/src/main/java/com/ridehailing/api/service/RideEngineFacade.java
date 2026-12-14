package com.ridehailing.api.service;

import com.ridehailing.api.dto.CaptainDtos.CaptainRatingResponse;
import com.ridehailing.api.dto.CaptainDtos.CaptainResponse;
import com.ridehailing.api.dto.CaptainDtos.GoOnlineRequest;
import com.ridehailing.api.dto.CaptainDtos.RegisterCaptainRequest;
import com.ridehailing.api.dto.CustomerDtos.CustomerResponse;
import com.ridehailing.api.dto.CustomerDtos.RegisterCustomerRequest;
import com.ridehailing.api.dto.CustomerDtos.WalletBalanceResponse;
import com.ridehailing.api.dto.CustomerDtos.WalletTopUpRequest;
import com.ridehailing.api.dto.LocationInputDto;
import com.ridehailing.api.dto.LocationResponseDto;
import com.ridehailing.api.dto.ReportDtos.DayEarningsResponse;
import com.ridehailing.api.dto.ReportDtos.DevOtpResponse;
import com.ridehailing.api.dto.ReportDtos.EarningsReportResponse;
import com.ridehailing.api.dto.ReportDtos.NotificationEntryResponse;
import com.ridehailing.api.dto.ReportDtos.VehicleTypeResponse;
import com.ridehailing.api.dto.RideDtos.BookRideRequest;
import com.ridehailing.api.dto.RideDtos.CancelRideRequest;
import com.ridehailing.api.dto.RideDtos.ChangeDestinationRequest;
import com.ridehailing.api.dto.RideDtos.FareEstimateRequest;
import com.ridehailing.api.dto.RideDtos.FareEstimateResponse;
import com.ridehailing.api.dto.RideDtos.FareReceiptResponse;
import com.ridehailing.api.dto.RideDtos.PaymentResultResponse;
import com.ridehailing.api.dto.RideDtos.RideResponse;
import com.ridehailing.api.dto.RideDtos.TimelineEntryDto;
import com.ridehailing.api.dto.RideDtos.VerifyOtpResponse;
import com.ridehailing.app.ChennaiWorld;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.model.vehicle.Vehicle;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.service.EarningsService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Thread-safe adapter bridging Spring REST controllers with the pure Java chennai-ride-core engine.
 */
@Service
public class RideEngineFacade {
    private final ChennaiWorld world;

    public RideEngineFacade(ChennaiWorld world) {
        this.world = world;
    }

    public synchronized List<VehicleTypeResponse> getVehicleTypes() {
        List<VehicleTypeResponse> list = new ArrayList<>();
        for (VehicleType vt : VehicleType.values()) {
            Vehicle ref = world.getFareService().getReferenceVehicle(vt);
            list.add(new VehicleTypeResponse(
                    vt,
                    vt.getDisplayName(),
                    vt.getSeatCapacity(),
                    ref.baseFare().toString(),
                    ref.perKmRate().toString(),
                    ref.perMinuteRate().toString(),
                    ref.minimumFare().toString(),
                    vt.getLateCancelFee().toString(),
                    vt.getNoShowFee().toString(),
                    ref.averageSpeedKmph(),
                    ref.peakSpeedKmph()
            ));
        }
        return list;
    }

    public synchronized List<LocationResponseDto> getKnownLocations() {
        return ChennaiPlaces.all().stream().map(this::toLocationDto).toList();
    }

    public synchronized CustomerResponse registerCustomer(RegisterCustomerRequest req) {
        Location loc = resolveLocation(req.location());
        Money initial = req.initialWalletBalance() == null
                ? Money.ZERO
                : Money.of(req.initialWalletBalance());
        Customer customer = world.getCustomerService().registerCustomer(
                req.name(), req.phone(), loc, req.upiId(), initial);
        return toCustomerDto(customer);
    }

    public synchronized List<CustomerResponse> listCustomers() {
        return world.getCustomerService().getAllCustomers().stream()
                .map(this::toCustomerDto)
                .toList();
    }

    public synchronized CustomerResponse getCustomer(String customerId) {
        return toCustomerDto(world.getCustomerService().findById(customerId));
    }

    public synchronized WalletBalanceResponse topUpWallet(String customerId, WalletTopUpRequest req) {
        world.getCustomerService().topUpWallet(customerId, Money.of(req.amount()));
        Customer c = world.getCustomerService().findById(customerId);
        return new WalletBalanceResponse(c.getId(), c.getWalletBalance().toString(),
                c.getTotalOutstandingFees().toString());
    }

    public synchronized WalletBalanceResponse getWalletBalance(String customerId) {
        Customer c = world.getCustomerService().findById(customerId);
        return new WalletBalanceResponse(c.getId(), c.getWalletBalance().toString(),
                c.getTotalOutstandingFees().toString());
    }

    public synchronized List<RideResponse> getCustomerRideHistory(String customerId) {
        Customer c = world.getCustomerService().findById(customerId);
        return c.getRideHistory().stream().map(this::toRideDto).toList();
    }

    public synchronized CaptainResponse registerCaptain(RegisterCaptainRequest req) {
        String colour = (req.vehicleColour() == null || req.vehicleColour().isBlank())
                ? "White" : req.vehicleColour().trim();
        Vehicle vehicle = switch (req.vehicleType()) {
            case BIKE -> new Bike(req.registrationNumber(), req.vehicleModel(), colour);
            case AUTO -> new Auto(req.registrationNumber(), req.vehicleModel(), colour);
            case CAB_ECONOMY -> new CabEconomy(req.registrationNumber(), req.vehicleModel(), colour);
            case CAB_PREMIUM -> new CabPremium(req.registrationNumber(), req.vehicleModel(), colour);
        };
        double maxKm = req.maxPreferredTripKm() == null
                ? Captain.DEFAULT_MAX_TRIP_KM
                : req.maxPreferredTripKm();
        Captain captain = world.getCaptainService().registerCaptain(
                req.name(), req.phone(), vehicle, maxKm);
        return toCaptainDto(captain);
    }

    public synchronized List<CaptainResponse> listCaptains() {
        return world.getCaptainService().getAllCaptains().stream()
                .map(this::toCaptainDto)
                .toList();
    }

    public synchronized CaptainResponse getCaptain(String captainId) {
        return toCaptainDto(world.getCaptainService().findById(captainId));
    }

    public synchronized CaptainResponse verifyCaptainKyc(String captainId) {
        world.getCaptainService().verifyKyc(captainId);
        return toCaptainDto(world.getCaptainService().findById(captainId));
    }

    public synchronized CaptainResponse goOnline(String captainId, GoOnlineRequest req)
            throws RideHailingException {
        Location loc = resolveLocation(req.location());
        world.getCaptainService().goOnline(captainId, loc, world.getClock().now());
        return toCaptainDto(world.getCaptainService().findById(captainId));
    }

    public synchronized CaptainResponse goOffline(String captainId) throws RideHailingException {
        world.getCaptainService().goOffline(captainId);
        return toCaptainDto(world.getCaptainService().findById(captainId));
    }

    public synchronized CaptainResponse settleCaptainDues(String captainId) {
        world.getCaptainService().settleDues(captainId);
        return toCaptainDto(world.getCaptainService().findById(captainId));
    }

    public synchronized List<DayEarningsResponse> getCaptainEarnings(String captainId) {
        world.getCaptainService().findById(captainId);
        return world.getEarningsService().getEarningsForCaptain(captainId).stream()
                .map(this::toDayEarningsDto)
                .toList();
    }

    public synchronized CaptainRatingResponse getCaptainRatings(String captainId) {
        return toCaptainRatingDto(world.getCaptainService().findById(captainId));
    }

    public synchronized List<FareEstimateResponse> estimateFares(FareEstimateRequest req)
            throws RideHailingException {
        Location pickup = resolveLocation(req.pickup());
        Location drop = resolveLocation(req.drop());
        return world.getRideService().estimateAllVehicles(pickup, drop).stream()
                .map(this::toFareEstimateDto)
                .toList();
    }

    public synchronized RideResponse bookRide(BookRideRequest req) throws RideHailingException {
        Customer customer = world.getCustomerService().findById(req.customerId());
        Location pickup = resolveLocation(req.pickup());
        Location drop = resolveLocation(req.drop());
        Ride ride = req.paymentMethod() == null
                ? world.getRideService().bookRide(customer, pickup, drop, req.vehicleType(), req.passengers())
                : world.getRideService().bookRide(customer, pickup, drop, req.vehicleType(),
                req.passengers(), req.paymentMethod(), req.couponCode());
        return toRideDto(ride);
    }

    public synchronized List<RideResponse> listRides() {
        return world.getRideService().getAllRides().stream().map(this::toRideDto).toList();
    }

    public synchronized RideResponse getRide(String rideId) {
        return toRideDto(world.getRideService().findById(rideId));
    }

    public synchronized RideResponse dispatchRide(String rideId) throws RideHailingException {
        Ride ride = world.getRideService().findById(rideId);
        world.getRideService().dispatchRide(ride);
        return toRideDto(ride);
    }

    public synchronized RideResponse captainArrives(String rideId) throws RideHailingException {
        Ride ride = world.getRideService().findById(rideId);
        world.getRideService().captainArrives(ride);
        return toRideDto(ride);
    }

    public synchronized VerifyOtpResponse verifyOtp(String rideId, String enteredOtp)
            throws InvalidRideStatusException {
        Ride ride = world.getRideService().findById(rideId);
        if (ride.getStatus() != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException(
                    "OTP verification requires CAPTAIN_ARRIVED status, current: " + ride.getStatus());
        }
        String expected = ride.revealOtpTo(ride.getRequest().getCustomer());
        boolean match = expected.equals(enteredOtp);
        return new VerifyOtpResponse(rideId, match,
                match ? "OTP matches; proceed to start ride" : "OTP does not match");
    }

    public synchronized RideResponse startRide(String rideId, String otp) throws RideHailingException {
        Ride ride = world.getRideService().findById(rideId);
        world.getRideService().startRide(ride, otp);
        return toRideDto(ride);
    }

    public synchronized RideResponse changeDestination(String rideId, ChangeDestinationRequest req)
            throws RideHailingException {
        Ride ride = world.getRideService().findById(rideId);
        Location newDrop = resolveLocation(req.newDrop());
        world.getRideService().changeDestination(ride, newDrop);
        return toRideDto(ride);
    }

    public synchronized PaymentResultResponse endRideEarly(String rideId) throws RideHailingException {
        Ride ride = world.getRideService().findById(rideId);
        Payable payable = world.getRideService().endRideEarly(ride);
        return toPaymentResultDto(ride, payable);
    }

    public synchronized PaymentResultResponse completeRide(String rideId) throws RideHailingException {
        Ride ride = world.getRideService().findById(rideId);
        Payable payable = world.getRideService().completeRide(ride);
        return toPaymentResultDto(ride, payable);
    }

    public synchronized PaymentResultResponse payRide(String rideId, PaymentMethod method)
            throws RideHailingException {
        Ride ride = world.getRideService().findById(rideId);
        Payable payable = ride.getStatus() == RideStatus.PAYMENT_PENDING
                ? world.getRideService().retryPayment(ride, method)
                : world.getRideService().completeRide(ride, method);
        return toPaymentResultDto(ride, payable);
    }

    public synchronized PaymentResultResponse retryPayment(String rideId, PaymentMethod method)
            throws RideHailingException {
        Ride ride = world.getRideService().findById(rideId);
        Payable payable = world.getRideService().retryPayment(ride, method);
        return toPaymentResultDto(ride, payable);
    }

    public synchronized RideResponse cancelRide(String rideId, CancelRideRequest req)
            throws RideHailingException {
        Ride ride = world.getRideService().findById(rideId);
        if (req.party() == CancellationReason.Party.CUSTOMER) {
            world.getRideService().cancelByCustomer(ride);
        } else if (req.party() == CancellationReason.Party.CAPTAIN) {
            world.getRideService().cancelNoShow(ride);
        } else {
            throw new IllegalArgumentException(
                    "Manual cancellation supports party CUSTOMER or CAPTAIN (no-show)");
        }
        return toRideDto(ride);
    }

    public synchronized CaptainRatingResponse rateCaptain(String rideId, int stars)
            throws InvalidRideStatusException {
        Ride ride = world.getRideService().findById(rideId);
        world.getRatingService().rateCaptain(ride, ride.getRequest().getCustomer(), stars);
        return toCaptainRatingDto(ride.getCaptain());
    }

    public synchronized CustomerResponse rateCustomer(String rideId, int stars)
            throws InvalidRideStatusException {
        Ride ride = world.getRideService().findById(rideId);
        world.getRatingService().rateCustomer(ride, ride.getCaptain(), stars);
        return toCustomerDto(ride.getRequest().getCustomer());
    }

    public synchronized List<CaptainRatingResponse> getLeaderboard() {
        return world.getRatingService().leaderboard().stream()
                .map(this::toCaptainRatingDto)
                .toList();
    }

    public synchronized List<CaptainRatingResponse> getFlaggedCaptains() {
        return world.getRatingService().flaggedCaptains().stream()
                .map(this::toCaptainRatingDto)
                .toList();
    }

    public synchronized EarningsReportResponse getEarningsReport() {
        EarningsService es = world.getEarningsService();
        List<DayEarningsResponse> days = es.getAllDayEarnings().stream()
                .map(this::toDayEarningsDto)
                .toList();
        return new EarningsReportResponse(
                es.getTotalPaidByCustomers().toString(),
                es.getTotalCaptainEarnings().toString(),
                es.getTotalPlatformCommission().toString(),
                es.getTotalGst().toString(),
                es.getTotalCashCollected().toString(),
                es.getTotalDigitalCollected().toString(),
                es.isBalanced(),
                days
        );
    }

    public synchronized List<NotificationEntryResponse> getAllNotifications() {
        return world.getNotificationLog().getAll().stream()
                .map(this::toNotificationDto)
                .toList();
    }

    public synchronized List<NotificationEntryResponse> getUserNotifications(String userId) {
        return world.getNotificationLog().getForUser(userId).stream()
                .map(this::toNotificationDto)
                .toList();
    }

    public synchronized LocalDateTime getClockTime() {
        return world.getClock().now();
    }

    public synchronized LocalDateTime advanceClockMinutes(long minutes) {
        world.getClock().advanceMinutes(minutes);
        return world.getClock().now();
    }

    public synchronized void setUpiBankOutage(String bankHandle, boolean active) {
        world.getPaymentService().setBankOutage(bankHandle, active);
    }

    public synchronized DevOtpResponse inspectOtpForDemo(String rideId) {
        Ride ride = world.getRideService().findById(rideId);
        Customer customer = ride.getRequest().getCustomer();
        return new DevOtpResponse(
                ride.getId(),
                customer.getId(),
                ride.revealOtpTo(customer),
                "Development/Demo OTP access only; never exposed on public ride endpoints."
        );
    }

    private Location resolveLocation(LocationInputDto dto) {
        if (dto.latitude() != null && dto.longitude() != null) {
            return new Location(dto.name(), dto.latitude(), dto.longitude());
        }
        Location known = ChennaiPlaces.findByName(dto.name());
        if (known != null) {
            return known;
        }
        throw new IllegalArgumentException(
                "Unknown Chennai landmark '" + dto.name() + "'. Supply latitude/longitude or use a known place.");
    }

    private LocationResponseDto toLocationDto(Location loc) {
        return new LocationResponseDto(loc.getName(), loc.getLatitude(), loc.getLongitude());
    }

    private CustomerResponse toCustomerDto(Customer c) {
        return new CustomerResponse(
                c.getId(),
                c.getName(),
                c.getPhone(),
                toLocationDto(c.getLocation()),
                c.getUpiId(),
                c.getWalletBalance().toString(),
                c.getTotalOutstandingFees().toString(),
                c.getAverageRating(),
                c.getRatingCount(),
                c.getUsedCoupons(),
                c.getRideHistory().stream().map(Ride::getId).toList()
        );
    }

    private CaptainResponse toCaptainDto(Captain c) {
        return new CaptainResponse(
                c.getId(),
                c.getName(),
                c.getPhone(),
                c.getStatus(),
                toLocationDto(c.getLocation()),
                c.getVehicle().getType(),
                c.getVehicle().getRegistrationNumber(),
                c.getVehicle().toString(),
                c.getMaxPreferredTripKm(),
                c.getDuesOwed().toString(),
                c.isBlockedForCash(),
                c.getAverageRating(),
                c.getRatingCount(),
                c.isFlagged(),
                c.getAcceptanceRate()
        );
    }

    private CaptainRatingResponse toCaptainRatingDto(Captain c) {
        return new CaptainRatingResponse(
                c.getId(),
                c.getName(),
                c.getAverageRating(),
                c.getRatingCount(),
                c.isFlagged(),
                c.getAcceptanceRate()
        );
    }

    private FareEstimateResponse toFareEstimateDto(FareEstimate est) {
        return new FareEstimateResponse(
                est.getVehicleType(),
                est.getVehicleType().getDisplayName(),
                est.getDistanceKm(),
                est.getEstimatedMinutes(),
                est.getSurgeMultiplier(),
                est.getBaseFareBeforeSurge().toString(),
                est.getSurgeCharge().toString(),
                est.getNightCharge().toString(),
                est.getEstimatedSubtotal().toString(),
                est.getEstimatedGst().toString(),
                est.getEstimatedTotal().toString()
        );
    }

    private FareReceiptResponse toReceiptDto(FareReceipt r) {
        if (r == null) return null;
        return new FareReceiptResponse(
                r.getActualDistanceKm(),
                r.getActualMinutes(),
                r.getWaitingMinutes(),
                r.getSurgeMultiplier(),
                r.isNightRide(),
                r.getBaseFare().toString(),
                r.getDistanceFare().toString(),
                r.getTimeFare().toString(),
                r.getMinimumFareAdjustment().toString(),
                r.getWaitingCharge().toString(),
                r.getSurgeCharge().toString(),
                r.getNightCharge().toString(),
                r.getTripFare().toString(),
                r.getCouponCode(),
                r.getCouponDiscount().toString(),
                r.getPreviousFeesTotal().toString(),
                r.getSubtotal().toString(),
                r.getGst().toString(),
                r.getTotal().toString()
        );
    }

    private RideResponse toRideDto(Ride ride) {
        return new RideResponse(
                ride.getId(),
                ride.getStatus(),
                ride.getRequest().getCustomer().getId(),
                ride.getRequest().getCustomer().getName(),
                ride.getCaptain() == null ? null : ride.getCaptain().getId(),
                ride.getCaptain() == null ? null : ride.getCaptain().getName(),
                ride.getRequest().getVehicleType(),
                ride.getRequest().getPassengers(),
                toLocationDto(ride.getRequest().getPickup()),
                toLocationDto(ride.getCurrentDrop()),
                ride.getLockedSurgeMultiplier(),
                ride.getRequest().getPaymentMethod(),
                ride.getPaymentMethodUsed(),
                toFareEstimateDto(ride.getFareEstimate()),
                toReceiptDto(ride.getReceipt()),
                ride.getCancellationReason(),
                ride.getCancellationFee().toString(),
                ride.getAssignedAt(),
                ride.getExpectedArrivalAt(),
                ride.getArrivedAt(),
                ride.getStartedAt(),
                ride.getExpectedDropAt(),
                ride.getCompletedAt(),
                ride.getOfferLog(),
                ride.getTimeline().stream()
                        .map(t -> new TimelineEntryDto(t.getTimestamp(), t.getStatus(), t.getNote()))
                        .toList()
        );
    }

    private PaymentResultResponse toPaymentResultDto(Ride ride, Payable payable) {
        return new PaymentResultResponse(
                ride.getId(),
                ride.getStatus(),
                payable.method(),
                payable.status(),
                payable.resultMessage(),
                toReceiptDto(ride.getReceipt())
        );
    }

    private DayEarningsResponse toDayEarningsDto(EarningsService.DayEarnings de) {
        return new DayEarningsResponse(
                de.getCaptainId(),
                de.getCaptainName(),
                de.getDate(),
                de.getRidesCompleted(),
                de.getGrossRideAmount().toString(),
                de.getRideCaptainEarnings().toString(),
                de.getNoShowFeeEarnings().toString(),
                de.getTotalCaptainEarnings().toString(),
                de.getPlatformCommission().toString(),
                de.getGstCollected().toString(),
                de.getCashCollected().toString(),
                de.getDigitalCollected().toString(),
                de.getDuesAdded().toString()
        );
    }

    private NotificationEntryResponse toNotificationDto(NotificationLog.Entry entry) {
        return new NotificationEntryResponse(
                entry.getTimestamp(),
                entry.getChannel(),
                entry.getUserId(),
                entry.getUserName(),
                entry.getEvent().name(),
                entry.getMessage()
        );
    }
}
