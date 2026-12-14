package com.ridehailing.app;

import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.PaymentPendingException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Console driver running the full 12-scenario simulated day in Chennai.
 */
public final class ChennaiRideApp {
    private ChennaiRideApp() {
    }

    public static void main(String[] args) {
        System.out.println("==========================================================================");
        System.out.println("             CHENNAI RIDE APP - SIMULATED WORKING DAY");
        System.out.println("==========================================================================");

        ChennaiWorld world = new ChennaiWorld();
        try {
            world.seedDefaultWorld();
        } catch (RideHailingException ex) {
            System.out.println("Seed error: " + ex.getMessage());
            return;
        }

        SimulatedClock clock = world.getClock();
        CustomerService customerService = world.getCustomerService();
        CaptainService captainService = world.getCaptainService();
        PaymentService paymentService = world.getPaymentService();
        EarningsService earningsService = world.getEarningsService();
        RatingService ratingService = world.getRatingService();
        RideService rideService = world.getRideService();

        List<Customer> customers = customerService.getAllCustomers();
        Customer arun = customers.get(0);
        Customer priya = customers.get(1);
        Customer vikram = customers.get(2);
        Customer divya = customers.get(3);
        Customer meena = customers.get(4);

        List<Captain> captains = captainService.getAllCaptains();
        Captain karthikPendingKyc = captains.get(1);
        Captain kumarNearDues = captains.get(3);

        List<Ride> completedRides = new ArrayList<>();

        System.out.println("Seeded " + customers.size() + " customers and " + captains.size() + " captains at "
                + clock.now());
        System.out.println("Pending KYC captain: " + karthikPendingKyc.getId() + " (" + karthikPendingKyc.getName()
                + ", status=" + karthikPendingKyc.getStatus() + ")");
        System.out.println();

        // 1. Fare estimates at 09:10 AM
        clock.advanceTo(LocalDateTime.of(2026, 12, 14, 9, 10));
        printHeader("1. FARE ESTIMATES: Egmore -> Tambaram at 09:10 AM");
        try {
            List<FareEstimate> estimates = rideService.estimateAllVehicles(
                    ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM);
            for (FareEstimate est : estimates) {
                System.out.println("  " + est);
            }
        } catch (RideHailingException ex) {
            System.out.println("  Friendly error: " + ex.getMessage());
        }

        // 2. Happy path: Cab Economy Egmore -> Tambaram paid by Wallet
        clock.advanceTo(LocalDateTime.of(2026, 12, 14, 9, 15));
        printHeader("2. HAPPY PATH: Cab Economy Egmore -> Tambaram (Wallet)");
        try {
            Ride ride2 = rideService.bookRide(arun, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_ECONOMY, 2, PaymentMethod.WALLET);
            rideService.dispatchRide(ride2);
            System.out.println("Offer Log:");
            for (String log : ride2.getOfferLog()) {
                System.out.println("  " + log);
            }
            clock.advanceTo(ride2.getExpectedArrivalAt());
            rideService.captainArrives(ride2);
            clock.advanceMinutes(1);
            String otp2 = ride2.revealOtpTo(arun);
            rideService.startRide(ride2, otp2);
            clock.advanceTo(ride2.getExpectedDropAt());
            Payable pay2 = rideService.completeRide(ride2);
            completedRides.add(ride2);
            System.out.println("Payment: " + pay2.resultMessage());
            System.out.println("Timeline:");
            System.out.print(ride2.timelineAsText());
            System.out.println("Receipt:");
            System.out.println(ride2.getReceipt().formatDetailed());
        } catch (RideHailingException ex) {
            System.out.println("  Friendly error: " + ex.getMessage());
        }

        // 3. Rejections: long trip rejected by nearest captain (maxPreferredTripKm=10), accepted by next
        clock.advanceTo(LocalDateTime.of(2026, 12, 14, 10, 15));
        printHeader("3. CAPTAIN REJECTION & ACCEPTANCE: T. Nagar -> Sholinganallur");
        try {
            Ride ride3 = rideService.bookRide(priya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.SHOLINGANALLUR,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.UPI);
            rideService.dispatchRide(ride3);
            System.out.println("Offer Log:");
            for (String log : ride3.getOfferLog()) {
                System.out.println("  " + log);
            }
            clock.advanceTo(ride3.getExpectedArrivalAt());
            rideService.captainArrives(ride3);
            clock.advanceMinutes(1);
            rideService.startRide(ride3, ride3.revealOtpTo(priya));
            clock.advanceTo(ride3.getExpectedDropAt());
            Payable pay3 = rideService.completeRide(ride3);
            completedRides.add(ride3);
            System.out.println("Completed by " + ride3.getCaptain().getId() + ": " + pay3.resultMessage());
        } catch (RideHailingException ex) {
            System.out.println("  Friendly error: " + ex.getMessage());
        }

        // 4. Late cancellation (4 minutes after assignment) -> fee carried to next ride
        clock.advanceMinutes(10);
        printHeader("4. LATE CANCELLATION: Customer cancels 4 min after assignment");
        try {
            Ride ride4a = rideService.bookRide(vikram, ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.ADYAR,
                    VehicleType.AUTO, 1, PaymentMethod.CASH);
            rideService.dispatchRide(ride4a);
            clock.advanceMinutes(4);
            Money fee4 = rideService.cancelByCustomer(ride4a);
            System.out.println("Cancelled " + ride4a.getId() + " after 4 min -> Late fee incurred: " + fee4);
            System.out.println("Vikram's outstanding fees: " + vikram.getOutstandingFees());

            clock.advanceMinutes(2);
            Ride ride4b = rideService.bookRide(vikram, ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.EGMORE,
                    VehicleType.AUTO, 1, PaymentMethod.CASH);
            rideService.dispatchRide(ride4b);
            clock.advanceTo(ride4b.getExpectedArrivalAt());
            rideService.captainArrives(ride4b);
            clock.advanceMinutes(1);
            rideService.startRide(ride4b, ride4b.revealOtpTo(vikram));
            clock.advanceTo(ride4b.getExpectedDropAt());
            rideService.completeRide(ride4b);
            completedRides.add(ride4b);
            System.out.println("Next ride " + ride4b.getId() + " receipt (includes previous cancellation fee):");
            System.out.println(ride4b.getReceipt().formatDetailed());
        } catch (RideHailingException ex) {
            System.out.println("  Friendly error: " + ex.getMessage());
        }

        // 5. No-show: captain waits 5 minutes and cancels; fee carried forward
        clock.advanceMinutes(15);
        printHeader("5. CUSTOMER NO-SHOW: Captain waits 5 minutes and cancels");
        try {
            Ride ride5a = rideService.bookRide(divya, ChennaiPlaces.ADYAR, ChennaiPlaces.MYLAPORE,
                    VehicleType.BIKE, 1, PaymentMethod.UPI);
            rideService.dispatchRide(ride5a);
            clock.advanceTo(ride5a.getExpectedArrivalAt());
            rideService.captainArrives(ride5a);
            clock.advanceMinutes(5);
            Money noShowFee = rideService.cancelNoShow(ride5a);
            System.out.println("No-show cancel on " + ride5a.getId() + " -> Fee: " + noShowFee);
            System.out.println("Divya's carried-forward fees: " + divya.getOutstandingFees());

            clock.advanceMinutes(3);
            Ride ride5b = rideService.bookRide(divya, ChennaiPlaces.ADYAR, ChennaiPlaces.GUINDY,
                    VehicleType.CAB_PREMIUM, 2, PaymentMethod.WALLET);
            rideService.dispatchRide(ride5b);
            clock.advanceTo(ride5b.getExpectedArrivalAt());
            rideService.captainArrives(ride5b);
            clock.advanceMinutes(1);
            rideService.startRide(ride5b, ride5b.revealOtpTo(divya));
            clock.advanceTo(ride5b.getExpectedDropAt());
            rideService.completeRide(ride5b);
            completedRides.add(ride5b);
            System.out.println("Next ride " + ride5b.getId() + " receipt (with carried-forward no-show fee):");
            System.out.println(ride5b.getReceipt().formatDetailed());
        } catch (RideHailingException ex) {
            System.out.println("  Friendly error: " + ex.getMessage());
        }

        // 6. Wrong OTP twice then right; plus separate ride with 3 wrong OTPs (auto-cancelled)
        clock.advanceMinutes(15);
        printHeader("6. WRONG OTP HANDLING: 2 wrong then valid, and 3 wrong auto-cancel");
        try {
            Ride ride6a = rideService.bookRide(meena, ChennaiPlaces.GUINDY, ChennaiPlaces.VELACHERY,
                    VehicleType.CAB_PREMIUM, 1, PaymentMethod.UPI);
            rideService.dispatchRide(ride6a);
            clock.advanceTo(ride6a.getExpectedArrivalAt());
            rideService.captainArrives(ride6a);
            clock.advanceMinutes(1);

            for (String badOtp : List.of("0000", "1111")) {
                try {
                    rideService.startRide(ride6a, badOtp);
                } catch (InvalidOtpException ex) {
                    System.out.println("  Caught expected OTP failure: " + ex.getMessage());
                }
            }
            rideService.startRide(ride6a, ride6a.revealOtpTo(meena));
            clock.advanceTo(ride6a.getExpectedDropAt());
            rideService.completeRide(ride6a);
            completedRides.add(ride6a);
            System.out.println("  Ride " + ride6a.getId() + " succeeded on 3rd OTP attempt: "
                    + ride6a.getReceipt().getTotal());

            clock.advanceMinutes(5);
            arun.updateLocation(ChennaiPlaces.TAMBARAM);
            Ride ride6b = rideService.bookRide(arun, ChennaiPlaces.TAMBARAM, ChennaiPlaces.CHROMEPET,
                    VehicleType.AUTO, 1, PaymentMethod.UPI);
            rideService.dispatchRide(ride6b);
            clock.advanceTo(ride6b.getExpectedArrivalAt());
            rideService.captainArrives(ride6b);
            clock.advanceMinutes(1);
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    rideService.startRide(ride6b, "999" + attempt);
                } catch (InvalidOtpException ex) {
                    System.out.println("  Attempt " + attempt + ": " + ex.getMessage());
                }
            }
            System.out.println("  Ride " + ride6b.getId() + " final status: " + ride6b.getStatus()
                    + " (" + ride6b.getCancellationReason() + ", fee=" + ride6b.getCancellationFee() + ")");
        } catch (RideHailingException ex) {
            System.out.println("  Friendly error: " + ex.getMessage());
        }

        // 7. Change destination mid-trip & End early on another ride
        clock.advanceMinutes(15);
        printHeader("7. DESTINATION CHANGE & END EARLY");
        try {
            Ride ride7a = rideService.bookRide(priya, ChennaiPlaces.SHOLINGANALLUR, ChennaiPlaces.EGMORE,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.UPI);
            rideService.dispatchRide(ride7a);
            clock.advanceTo(ride7a.getExpectedArrivalAt());
            rideService.captainArrives(ride7a);
            clock.advanceMinutes(1);
            rideService.startRide(ride7a, ride7a.revealOtpTo(priya));
            clock.advanceMinutes(10);
            rideService.changeDestination(ride7a, ChennaiPlaces.ADYAR);
            clock.advanceTo(ride7a.getExpectedDropAt());
            rideService.completeRide(ride7a);
            completedRides.add(ride7a);
            System.out.println("Changed-destination ride " + ride7a.getId() + " completed at "
                    + ride7a.getCurrentDrop().getName() + ", total=" + ride7a.getReceipt().getTotal());

            clock.advanceMinutes(5);
            Ride ride7b = rideService.bookRide(meena, ChennaiPlaces.VELACHERY, ChennaiPlaces.ANNA_NAGAR,
                    VehicleType.CAB_PREMIUM, 2, PaymentMethod.WALLET);
            rideService.dispatchRide(ride7b);
            clock.advanceTo(ride7b.getExpectedArrivalAt());
            rideService.captainArrives(ride7b);
            clock.advanceMinutes(1);
            rideService.startRide(ride7b, ride7b.revealOtpTo(meena));
            clock.advanceMinutes(12);
            Payable pay7b = rideService.endRideEarly(ride7b);
            completedRides.add(ride7b);
            System.out.println("Ended-early ride " + ride7b.getId() + " stopped at "
                    + ride7b.getCurrentDrop().getName() + " (" + String.format("%.2f km", ride7b.actualDistanceKm())
                    + "), " + pay7b.resultMessage());
        } catch (RideHailingException ex) {
            System.out.println("  Friendly error: " + ex.getMessage());
        }

        // 8. UPI failure during bank outage -> PAYMENT_PENDING -> booking refused -> retry Cash succeeds
        clock.advanceMinutes(15);
        printHeader("8. UPI BANK OUTAGE, PAYMENT_PENDING & CASH RETRY");
        paymentService.setBankOutage("okicici", true);
        try {
            Ride ride8 = rideService.bookRide(priya, ChennaiPlaces.ADYAR, ChennaiPlaces.T_NAGAR,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.UPI);
            rideService.dispatchRide(ride8);
            clock.advanceTo(ride8.getExpectedArrivalAt());
            rideService.captainArrives(ride8);
            clock.advanceMinutes(1);
            rideService.startRide(ride8, ride8.revealOtpTo(priya));
            clock.advanceTo(ride8.getExpectedDropAt());
            Payable failedPay = rideService.completeRide(ride8);
            System.out.println("  Initial payment status: " + failedPay.status() + " -> " + failedPay.resultMessage());
            System.out.println("  Ride status is now: " + ride8.getStatus());

            try {
                rideService.bookRide(priya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.EGMORE,
                        VehicleType.BIKE, 1, PaymentMethod.CASH);
            } catch (PaymentPendingException ex) {
                System.out.println("  Blocked new booking as expected: " + ex.getMessage());
            }

            clock.advanceMinutes(2);
            Payable retryPay = rideService.retryPayment(ride8, PaymentMethod.CASH);
            completedRides.add(ride8);
            System.out.println("  Retry result: " + retryPay.status() + " -> " + retryPay.resultMessage());
            System.out.println("  Ride status after retry: " + ride8.getStatus());
        } catch (RideHailingException ex) {
            System.out.println("  Friendly error: " + ex.getMessage());
        } finally {
            paymentService.setBankOutage("okicici", false);
        }

        // 9. Cash dues exceeding ₹500: captain crosses limit and is skipped for next cash ride
        clock.advanceMinutes(15);
        printHeader("9. CASH DUES > ₹500: Captain crosses threshold and is skipped");
        try {
            System.out.println("  Before cash ride, " + kumarNearDues.getId() + " (" + kumarNearDues.getName()
                    + ") owes " + kumarNearDues.getDuesOwed());
            Ride ride9a = rideService.bookRide(priya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.KOYAMBEDU,
                    VehicleType.AUTO, 1, PaymentMethod.CASH);
            rideService.dispatchRide(ride9a);
            clock.advanceTo(ride9a.getExpectedArrivalAt());
            rideService.captainArrives(ride9a);
            clock.advanceMinutes(1);
            rideService.startRide(ride9a, ride9a.revealOtpTo(priya));
            clock.advanceTo(ride9a.getExpectedDropAt());
            rideService.completeRide(ride9a);
            completedRides.add(ride9a);
            System.out.println("  After cash ride, " + kumarNearDues.getId() + " owes "
                    + kumarNearDues.getDuesOwed() + " (blockedForCash=" + kumarNearDues.isBlockedForCash() + ")");

            clock.advanceMinutes(5);
            Ride ride9b = rideService.bookRide(priya, ChennaiPlaces.KOYAMBEDU, ChennaiPlaces.ANNA_NAGAR,
                    VehicleType.AUTO, 1, PaymentMethod.CASH);
            rideService.dispatchRide(ride9b);
            System.out.println("  Next cash ride offer log:");
            for (String log : ride9b.getOfferLog()) {
                System.out.println("    " + log);
            }
            clock.advanceTo(ride9b.getExpectedArrivalAt());
            rideService.captainArrives(ride9b);
            clock.advanceMinutes(1);
            rideService.startRide(ride9b, ride9b.revealOtpTo(priya));
            clock.advanceTo(ride9b.getExpectedDropAt());
            rideService.completeRide(ride9b);
            completedRides.add(ride9b);
            System.out.println("  Ride " + ride9b.getId() + " completed by " + ride9b.getCaptain().getId());
        } catch (RideHailingException ex) {
            System.out.println("  Friendly error: " + ex.getMessage());
        }

        // 10. Night ride at 11:30 PM with FIRSTRIDE coupon
        clock.advanceTo(LocalDateTime.of(2026, 12, 14, 23, 30));
        printHeader("10. NIGHT RIDE (11:30 PM) WITH FIRSTRIDE COUPON");
        try {
            meena.updateLocation(ChennaiPlaces.VELACHERY);
            Ride ride10 = rideService.bookRide(meena, ChennaiPlaces.VELACHERY, ChennaiPlaces.CHENNAI_AIRPORT,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.UPI, "FIRSTRIDE");
            rideService.dispatchRide(ride10);
            clock.advanceTo(ride10.getExpectedArrivalAt());
            rideService.captainArrives(ride10);
            clock.advanceMinutes(1);
            rideService.startRide(ride10, ride10.revealOtpTo(meena));
            clock.advanceTo(ride10.getExpectedDropAt());
            rideService.completeRide(ride10);
            completedRides.add(ride10);
            System.out.println("Night ride " + ride10.getId() + " receipt:");
            System.out.println(ride10.getReceipt().formatDetailed());
        } catch (RideHailingException ex) {
            System.out.println("  Friendly error: " + ex.getMessage());
        }

        // 11. Ratings for all completed rides, leaderboard, and flagged captains
        printHeader("11. RATINGS, LEADERBOARD & FLAGGED CAPTAINS");
        int idx = 0;
        for (Ride r : completedRides) {
            try {
                int capStars = (idx % 3 == 0) ? 5 : (idx % 3 == 1 ? 4 : 5);
                if ("CAP-2003".equals(r.getCaptain().getId())) {
                    capStars = 4; // keeps CAP-2003 flagged (< 4.0 after >= 5 ratings)
                }
                ratingService.rateCaptain(r, r.getRequest().getCustomer(), capStars);
                ratingService.rateCustomer(r, r.getCaptain(), 5);
            } catch (RideHailingException ex) {
                System.out.println("  Rating error: " + ex.getMessage());
            }
            idx++;
        }
        System.out.println("Captain Leaderboard:");
        for (Captain c : ratingService.leaderboard()) {
            System.out.printf("  %-8s %-14s | Avg: %.2f (%d ratings) | Acceptance: %.0f%%%n",
                    c.getId(), c.getName(), c.getAverageRating(), c.getRatingCount(), c.getAcceptanceRate());
        }
        System.out.println("Flagged Captains (< 4.0 with >= 5 ratings):");
        List<Captain> flagged = ratingService.flaggedCaptains();
        if (flagged.isEmpty()) {
            System.out.println("  (None)");
        } else {
            for (Captain c : flagged) {
                System.out.printf("  FLAGGED: %s (%s) - Avg %.2f over %d ratings%n",
                        c.getId(), c.getName(), c.getAverageRating(), c.getRatingCount());
            }
        }

        // 12. End-of-day earnings report
        printHeader("12. END-OF-DAY EARNINGS REPORT");
        System.out.println(earningsService.formatEndOfDayReport(captainService.getAllCaptains()));
        System.out.println();
        System.out.println("Sample Notification Log for " + priya.getName() + " (" + priya.getId() + "):");
        System.out.print(world.getNotificationLog().formatForUser(priya));
    }

    private static void printHeader(String title) {
        System.out.println();
        System.out.println("--------------------------------------------------------------------------");
        System.out.println(title);
        System.out.println("--------------------------------------------------------------------------");
    }
}
