package com.ridehailing.check;

import com.ridehailing.app.ChennaiWorld;
import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.notification.WhatsAppNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * Automated self-check test suite covering 30 domain, pricing, state-machine, and accounting checks.
 */
public final class SelfCheck {
    private int passed = 0;
    private int total = 0;

    public static void main(String[] args) {
        SelfCheck suite = new SelfCheck();
        suite.runAll();
    }

    private void check(String name, boolean condition) {
        total++;
        if (condition) {
            passed++;
            System.out.printf("PASS [%02d] %s%n", total, name);
        } else {
            System.out.printf("FAIL [%02d] %s%n", total, name);
        }
    }

    public int getPassed() {
        return passed;
    }

    public int getTotal() {
        return total;
    }

    public void runAll() {
        System.out.println("==========================================================================");
        System.out.println("               CHENNAI RIDE APP - SELF-CHECK TEST SUITE");
        System.out.println("==========================================================================");

        FareService fareService = new FareService();

        // 1. Money rounding HALF_UP
        check("Money.of(\"10.005\") rounds HALF_UP to ₹10.01",
                Money.of("10.005").equals(Money.of("10.01")));

        // 2. Negative money throws IllegalArgumentException
        boolean negThrew = false;
        try {
            Money.of(10).minus(Money.of(20));
        } catch (IllegalArgumentException ex) {
            negThrew = true;
        }
        check("Money.of(10).minus(Money.of(20)) throws IllegalArgumentException", negThrew);

        // 3. Invalid registration plate rejected
        boolean plateThrew = false;
        try {
            new Bike("KA-01-AB-1234", "Splendor");
        } catch (IllegalArgumentException ex) {
            plateThrew = true;
        }
        check("Non-TN plate KA-01-AB-1234 throws IllegalArgumentException", plateThrew);

        // 4. Bike minimum fare ₹25.00
        Bike testBike = new Bike("TN-09-AB-1234", "Splendor");
        check("Bike 1 km, 3 min enforces minimum fare ₹25.00",
                testBike.calculateBaseFare(1.0, 3).equals(Money.of(25)));

        // 5. Worked Example 1: Day Cab Economy, 10 km, 25 min, no surge -> ₹238.88
        CabEconomy testCab = new CabEconomy("TN-09-CD-5678", "Dzire");
        FareReceipt ex1 = fareService.buildReceipt(testCab, 10.0, 25, 0, 1.0, false, null, List.of());
        check("Worked Example 1 total is ₹238.88",
                ex1.getTotal().equals(Money.of("238.88")));

        // 6. Worked Example 2: Night Auto, 8 km, 20 min, surge 1.2, 6 min wait, FIRSTRIDE, ₹25 fee -> ₹178.00
        Auto testAuto = new Auto("TN-01-EF-9012", "Bajaj RE");
        Captain feeCaptain = new Captain("Fee Captain", "+91 98400 00001", testAuto);
        OutstandingFee oldNoShowFee = new OutstandingFee(
                Money.of(25), feeCaptain, "RIDE-4999",
                CancellationReason.CUSTOMER_NO_SHOW, LocalDateTime.of(2026, 12, 13, 21, 0));
        FareReceipt ex2 = fareService.buildReceipt(
                testAuto, 8.0, 20, 6, 1.2, true, "FIRSTRIDE", List.of(oldNoShowFee));
        check("Worked Example 2 total is ₹178.00",
                ex2.getTotal().equals(Money.of("178.00")));

        // 7. Surge: peak, hotspot, 4 open requests, 2 free captains -> 1.8
        double surgeHotspot = fareService.calculateSurge(
                ChennaiPlaces.CHENNAI_CENTRAL, VehicleType.CAB_ECONOMY,
                LocalDateTime.of(2026, 12, 14, 9, 0), 4, 2);
        check("Surge (peak + hotspot + 4 open + 2 free) is 1.8",
                Double.compare(surgeHotspot, 1.8) == 0);

        // 8. Surge with 0 free captains at 3 PM -> 1.5
        double surgeZeroSupply = fareService.calculateSurge(
                ChennaiPlaces.EGMORE, VehicleType.BIKE,
                LocalDateTime.of(2026, 12, 14, 15, 0), 0, 0);
        check("Surge with 0 free captains at 3 PM is 1.5",
                Double.compare(surgeZeroSupply, 1.5) == 0);

        // Setup isolated world for lifecycle checks 9-25+
        ChennaiWorld w = new ChennaiWorld(LocalDateTime.of(2026, 12, 14, 10, 0));
        Customer c1 = w.getCustomerService().registerCustomer(
                "Test User 1", "+91 98400 11111", ChennaiPlaces.EGMORE, "u1@okhdfcbank", Money.of(500));
        Customer c2 = w.getCustomerService().registerCustomer(
                "Test User 2", "+91 98400 22222", ChennaiPlaces.EGMORE, "u2@okicici", Money.of(50));
        Captain capCab = w.getCaptainService().registerCaptain(
                "Cap Cab", "+91 98400 33333", new CabEconomy("TN-09-XY-1111", "Aura"));
        capCab.verifyKyc();
        try {
            capCab.goOnline(ChennaiPlaces.EGMORE, w.getClock().now());
        } catch (RideHailingException ignored) {
        }

        // 9. Booking with an active ride throws ActiveRideExistsException
        Ride activeRide = null;
        boolean activeThrew = false;
        try {
            activeRide = w.getRideService().bookRide(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH);
            w.getRideService().bookRide(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.ADYAR,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH);
        } catch (ActiveRideExistsException ex) {
            activeThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("Booking with an active ride throws ActiveRideExistsException", activeThrew);

        // 10. 4 passengers on an Auto throws InvalidBookingException
        boolean autoCapThrew = false;
        try {
            w.getRideService().bookRide(c2, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
                    VehicleType.AUTO, 4, PaymentMethod.CASH);
        } catch (InvalidBookingException ex) {
            autoCapThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("4 passengers on an Auto throws InvalidBookingException", autoCapThrew);

        // 11. Calling start() while CAPTAIN_ASSIGNED throws InvalidRideStatusException
        boolean startEarlyThrew = false;
        try {
            w.getRideService().dispatchRide(activeRide);
            w.getRideService().startRide(activeRide, activeRide.revealOtpTo(c1));
        } catch (InvalidRideStatusException ex) {
            startEarlyThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("Calling start() while CAPTAIN_ASSIGNED throws InvalidRideStatusException", startEarlyThrew);

        // 12. Cancelling an IN_PROGRESS ride throws InvalidRideStatusException
        boolean cancelInProgThrew = false;
        try {
            w.getClock().advanceTo(activeRide.getExpectedArrivalAt());
            w.getRideService().captainArrives(activeRide);
            w.getClock().advanceMinutes(1);
            w.getRideService().startRide(activeRide, activeRide.revealOtpTo(c1));
            w.getRideService().cancelByCustomer(activeRide);
        } catch (InvalidRideStatusException ex) {
            cancelInProgThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("Cancelling an IN_PROGRESS ride throws InvalidRideStatusException", cancelInProgThrew);

        // 14. Changing destination twice throws on second call
        boolean secondDestThrew = false;
        try {
            w.getClock().advanceMinutes(3);
            w.getRideService().changeDestination(activeRide, ChennaiPlaces.ADYAR);
            w.getRideService().changeDestination(activeRide, ChennaiPlaces.GUINDY);
        } catch (InvalidRideStatusException ex) {
            secondDestThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("Changing destination twice throws InvalidRideStatusException on second call", secondDestThrew);

        // Complete activeRide so c1 & capCab are free for further checks
        try {
            w.getClock().advanceTo(activeRide.getExpectedDropAt());
            w.getRideService().completeRide(activeRide);
        } catch (RideHailingException ignored) {
        }

        // 13. Third wrong OTP cancels ride with OTP_FAILED, fee ₹0
        Ride otpRide = null;
        try {
            c1.updateLocation(ChennaiPlaces.ADYAR);
            otpRide = w.getRideService().bookRide(c1, ChennaiPlaces.ADYAR, ChennaiPlaces.T_NAGAR,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH);
            w.getRideService().dispatchRide(otpRide);
            w.getClock().advanceTo(otpRide.getExpectedArrivalAt());
            w.getRideService().captainArrives(otpRide);
            for (int i = 0; i < 3; i++) {
                try {
                    w.getRideService().startRide(otpRide, "0000");
                } catch (InvalidOtpException ignored) {
                }
            }
        } catch (RideHailingException ignored) {
        }
        check("Third wrong OTP cancels ride with OTP_FAILED and fee ₹0",
                otpRide != null
                        && otpRide.getStatus() == RideStatus.CANCELLED
                        && otpRide.getCancellationReason() == CancellationReason.OTP_FAILED
                        && otpRide.getCancellationFee().isZero());

        // 15. Customer cancels within 2 min -> Fee ₹0
        Money cancelFeeWithin2 = null;
        try {
            Ride quickCancel = w.getRideService().bookRide(c1, ChennaiPlaces.ADYAR, ChennaiPlaces.GUINDY,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH);
            w.getRideService().dispatchRide(quickCancel);
            w.getClock().advanceMinutes(1);
            cancelFeeWithin2 = w.getRideService().cancelByCustomer(quickCancel);
        } catch (RideHailingException ignored) {
        }
        check("Customer cancels within 2 min incurs ₹0.00 fee",
                Money.ZERO.equals(cancelFeeWithin2));

        // 16. Wallet ₹50, fare ₹238.88 -> InsufficientWalletBalanceException, balance still ₹50
        boolean walletInsufficient = false;
        try {
            Ride walletRide = new Ride(
                    new com.ridehailing.model.ride.RideRequest(
                            c2, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                            VehicleType.CAB_ECONOMY, 1, PaymentMethod.WALLET, null, w.getClock().now()),
                    1.0, fareService.estimateFare(ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                            VehicleType.CAB_ECONOMY, w.getClock().now(), 0, 1),
                    new Random(1));
            w.getCaptainService().findById(capCab.getId());
            capCab.acceptRide(walletRide.getId(), w.getClock().now());
            walletRide.assignCaptain(capCab, w.getClock().now(), w.getClock().now().plusMinutes(1));
            w.getClock().advanceMinutes(1);
            capCab.reachPickup(ChennaiPlaces.EGMORE);
            walletRide.markArrived(w.getClock().now());
            walletRide.start(walletRide.revealOtpTo(c2), w.getClock().now(), 25);
            w.getClock().advanceMinutes(25);
            walletRide.reachDestination(w.getClock().now());
            walletRide.attachReceipt(ex1); // ₹238.88
            w.getPaymentService().processPayment(walletRide, PaymentMethod.WALLET);
        } catch (InsufficientWalletBalanceException ex) {
            walletInsufficient = true;
        } catch (RideHailingException ignored) {
        } finally {
            if (capCab.getStatus() == com.ridehailing.model.user.CaptainStatus.ON_RIDE) {
                capCab.releaseFromCancelledRide(ChennaiPlaces.EGMORE, w.getClock().now());
            }
        }
        check("Wallet ₹50 vs ₹238.88 throws InsufficientWalletBalanceException & keeps ₹50",
                walletInsufficient && c2.getWalletBalance().equals(Money.of(50)));

        // 17. Paying a COMPLETED ride again throws InvalidRideStatusException
        boolean doublePayThrew = false;
        try {
            w.getPaymentService().processPayment(activeRide, PaymentMethod.CASH);
        } catch (InvalidRideStatusException ex) {
            doublePayThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("Paying a COMPLETED ride again throws InvalidRideStatusException", doublePayThrew);

        // 18. Captain with ₹540 dues on a cash ride is not eligible
        Captain highDuesCap = w.getCaptainService().registerCaptain(
                "High Dues", "+91 98400 44444",
                new CabEconomy("TN-09-ZZ-2222", "Dzire"), 60.0, 0, 0, Money.of(540));
        highDuesCap.verifyKyc();
        try {
            highDuesCap.goOnline(ChennaiPlaces.EGMORE, w.getClock().now());
        } catch (RideHailingException ignored) {
        }
        Ride cashProbe = null;
        try {
            cashProbe = w.getRideService().bookRide(c2, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH);
        } catch (RideHailingException ignored) {
        }
        String ineligReason = cashProbe == null ? null
                : w.getMatchingService().ineligibilityReason(highDuesCap, cashProbe, w.getClock().now());
        check("Captain with ₹540 dues is ineligible for a cash ride",
                ineligReason != null && ineligReason.contains("blocked for cash"));

        // 19. Captain on a ride calls goOffline() -> CaptainBusyException
        boolean busyOfflineThrew = false;
        try {
            w.getRideService().dispatchRide(cashProbe);
            cashProbe.getCaptain().goOffline();
        } catch (CaptainBusyException ex) {
            busyOfflineThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("Captain ON_RIDE calling goOffline() throws CaptainBusyException", busyOfflineThrew);

        // 20. Rating a cancelled ride throws InvalidRideStatusException
        boolean rateCancelledThrew = false;
        try {
            w.getRatingService().rateCaptain(otpRide, c1, 5);
        } catch (InvalidRideStatusException ex) {
            rateCancelledThrew = true;
        }
        check("Rating a cancelled ride throws InvalidRideStatusException", rateCancelledThrew);

        // 21. SmsNotifier.handles(RIDE_STARTED) is false
        SmsNotifier sms = new SmsNotifier(w.getNotificationLog(), w.getClock());
        check("SmsNotifier.handles(RIDE_STARTED) is false and CAPTAIN_ASSIGNED is true",
                !sms.handles(RideEvent.RIDE_STARTED) && sms.handles(RideEvent.CAPTAIN_ASSIGNED));

        // 22. Another customer asks for the OTP -> IllegalArgumentException
        boolean otpSecurityThrew = false;
        try {
            cashProbe.revealOtpTo(c1);
        } catch (IllegalArgumentException ex) {
            otpSecurityThrew = true;
        }
        check("Another customer requesting OTP throws IllegalArgumentException", otpSecurityThrew);

        // 23. getRideHistory().add(...) throws UnsupportedOperationException
        boolean unmodThrew = false;
        try {
            c1.getRideHistory().add(cashProbe);
        } catch (UnsupportedOperationException ex) {
            unmodThrew = true;
        }
        check("Customer.getRideHistory().add(...) throws UnsupportedOperationException", unmodThrew);

        // 24. Two Money.of(20) objects -> equals is true
        check("Two Money.of(20) instances are equal",
                Money.of(20).equals(Money.of("20.00")));

        // 25. End of the day -> EarningsService.isBalanced() is true
        check("EarningsService.isBalanced() is true after rides",
                w.getEarningsService().isBalanced());

        // 26. Worked Example 3 exact earnings & dues split
        EarningsService ex3Earnings = new EarningsService();
        Captain rideCapEx3 = new Captain("Ride Cap Ex3", "+91 98400 55555", testAuto);
        ex3Earnings.recordPayment(ex2, rideCapEx3, PaymentMethod.CASH, LocalDate.of(2026, 12, 14));
        EarningsService.DayEarnings rideCapDay = ex3Earnings.getEarningsForCaptain(rideCapEx3.getId()).get(0);
        EarningsService.DayEarnings feeCapDay = ex3Earnings.getEarningsForCaptain(feeCaptain.getId()).get(0);
        boolean ex3Matches = rideCapDay.getRideCaptainEarnings().equals(Money.of("115.62"))
                && feeCapDay.getNoShowFeeEarnings().equals(Money.of("20.00"))
                && ex3Earnings.getTotalPlatformCommission().equals(Money.of("33.90"))
                && ex3Earnings.getTotalGst().equals(Money.of("8.48"))
                && rideCapEx3.getDuesOwed().equals(Money.of("62.38"))
                && ex3Earnings.isBalanced();
        check("Worked Example 3 exact split (₹115.62, ₹20.00, comm ₹33.90, GST ₹8.48, dues ₹62.38)", ex3Matches);

        // 27. Out-of-service-area pickup throws OutOfServiceAreaException
        boolean outAreaThrew = false;
        try {
            Location mahabalipuram = new Location("Mahabalipuram", 12.6208, 80.1945);
            w.getRideService().bookRide(c1, ChennaiPlaces.ADYAR, mahabalipuram, VehicleType.CAB_ECONOMY, 1);
        } catch (OutOfServiceAreaException ex) {
            outAreaThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("Drop outside Chennai Metro throws OutOfServiceAreaException", outAreaThrew);

        // 28. Coupon reuse by same customer throws InvalidBookingException
        boolean couponReuseThrew = false;
        try {
            Customer couponUser = w.getCustomerService().registerCustomer(
                    "Coupon Tester", "+91 98400 66666", ChennaiPlaces.EGMORE, "ct@oksbi", Money.of(1000));
            Captain couponCap = w.getCaptainService().registerCaptain(
                    "Coupon Cap", "+91 98400 77777", new CabEconomy("TN-09-CC-3333", "Swift"));
            couponCap.verifyKyc();
            couponCap.goOnline(ChennaiPlaces.EGMORE, w.getClock().now());
            Ride firstCouponRide = w.getRideService().bookRide(couponUser, ChennaiPlaces.EGMORE,
                    ChennaiPlaces.T_NAGAR, VehicleType.CAB_ECONOMY, 1, PaymentMethod.WALLET, "FIRSTRIDE");
            w.getRideService().dispatchRide(firstCouponRide);
            w.getClock().advanceTo(firstCouponRide.getExpectedArrivalAt());
            w.getRideService().captainArrives(firstCouponRide);
            w.getClock().advanceMinutes(1);
            w.getRideService().startRide(firstCouponRide, firstCouponRide.revealOtpTo(couponUser));
            w.getClock().advanceTo(firstCouponRide.getExpectedDropAt());
            w.getRideService().completeRide(firstCouponRide);
            w.getRideService().bookRide(couponUser, ChennaiPlaces.T_NAGAR, ChennaiPlaces.EGMORE,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.WALLET, "FIRSTRIDE");
        } catch (InvalidBookingException ex) {
            couponReuseThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("Reusing FIRSTRIDE coupon by same customer throws InvalidBookingException", couponReuseThrew);

        // 29. Location value equality by coordinates (ignoring name)
        Location locA = new Location("Egmore Station", 13.0732, 80.2609);
        Location locB = new Location("Egmore Metro", 13.0732, 80.2609);
        check("Location equality depends on coordinates only", locA.equals(locB) && locA.hashCode() == locB.hashCode());

        // 30. Open/Closed Principle: WhatsAppNotifier works without modifying RideService
        SimulatedClock waClock = new SimulatedClock(LocalDateTime.of(2026, 12, 14, 16, 0));
        NotificationLog waLog = new NotificationLog();
        Notifier whatsapp = new WhatsAppNotifier(waLog, waClock);
        CustomerService cs = new CustomerService();
        CaptainService cps = new CaptainService();
        FareService fs = new FareService();
        MatchingService ms = new MatchingService(fs);
        PaymentService ps = new PaymentService(new Random(9));
        EarningsService es = new EarningsService();
        RideService rs = new RideService(cs, cps, fs, ms, ps, es, waClock,
                List.of(new PushNotifier(waLog, waClock), sms, whatsapp), new Random(9));
        Customer waCust = cs.registerCustomer("WA User", "+91 98400 88888", ChennaiPlaces.EGMORE, "wa@okaxis");
        Captain waCap = cps.registerCaptain("WA Cap", "+91 98400 99999", new Bike("TN-09-WA-4444", "Shine"));
        waCap.verifyKyc();
        try {
            waCap.goOnline(ChennaiPlaces.EGMORE, waClock.now());
            Ride waRide = rs.bookRide(waCust, ChennaiPlaces.EGMORE, ChennaiPlaces.CHENNAI_CENTRAL,
                    VehicleType.BIKE, 1, PaymentMethod.CASH);
            rs.dispatchRide(waRide);
        } catch (RideHailingException ignored) {
        }
        boolean hasWhatsAppAssign = waLog.getAll().stream()
                .anyMatch(e -> "WHATSAPP".equals(e.getChannel()) && e.getEvent() == RideEvent.CAPTAIN_ASSIGNED);
        boolean hasNoWhatsAppReq = waLog.getAll().stream()
                .noneMatch(e -> "WHATSAPP".equals(e.getChannel()) && e.getEvent() == RideEvent.RIDE_REQUESTED);
        check("WhatsAppNotifier plugs into RideService via Notifier interface (OCP)",
                hasWhatsAppAssign && hasNoWhatsAppReq);

        // 31. UPI bank outage returns FAILED and leaves ride PAYMENT_PENDING, retry Cash succeeds
        boolean upiRetryOk = false;
        try {
            Customer upiCust = cs.registerCustomer("UPI User", "+91 98400 88889", ChennaiPlaces.EGMORE, "upitester@okaxis");
            Captain upiCap = cps.registerCaptain("UPI Cap", "+91 98400 99998", new Bike("TN-09-UB-4445", "Shine"));
            upiCap.verifyKyc();
            upiCap.goOnline(ChennaiPlaces.EGMORE, waClock.now());
            ps.setBankOutage("okaxis", true);
            Ride upiRide = rs.bookRide(upiCust, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
                    VehicleType.BIKE, 1, PaymentMethod.UPI);
            rs.dispatchRide(upiRide);
            waClock.advanceTo(upiRide.getExpectedArrivalAt());
            rs.captainArrives(upiRide);
            waClock.advanceMinutes(1);
            rs.startRide(upiRide, upiRide.revealOtpTo(upiCust));
            waClock.advanceTo(upiRide.getExpectedDropAt());
            Payable failRes = rs.completeRide(upiRide);
            boolean pendingAfterFail = failRes.status() == PaymentStatus.FAILED
                    && upiRide.getStatus() == RideStatus.PAYMENT_PENDING;
            Payable retryRes = rs.retryPayment(upiRide, PaymentMethod.CASH);
            upiRetryOk = pendingAfterFail
                    && retryRes.status() == PaymentStatus.SUCCESS
                    && upiRide.getStatus() == RideStatus.COMPLETED
                    && es.isBalanced();
        } catch (RideHailingException ignored) {
        }
        check("UPI outage moves ride to PAYMENT_PENDING and Cash retry completes + balances", upiRetryOk);

        System.out.println("--------------------------------------------------------------------------");
        System.out.printf("SUMMARY: %d / %d checks PASSED%n", passed, total);
        System.out.println("==========================================================================");
        if (passed != total) {
            System.exit(1);
        }
    }
}
