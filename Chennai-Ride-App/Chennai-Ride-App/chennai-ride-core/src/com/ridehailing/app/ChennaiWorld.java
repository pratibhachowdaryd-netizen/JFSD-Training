package com.ridehailing.app;

import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * Deterministic composition root and seed data for the Chennai Ride App simulation.
 */
public final class ChennaiWorld {
    public static final long RANDOM_SEED = 20261214L;

    private final SimulatedClock clock;
    private final Random random;
    private final NotificationLog notificationLog;
    private final CustomerService customerService;
    private final CaptainService captainService;
    private final FareService fareService;
    private final MatchingService matchingService;
    private final PaymentService paymentService;
    private final EarningsService earningsService;
    private final RatingService ratingService;
    private final RideService rideService;

    public ChennaiWorld() {
        this(LocalDateTime.of(2026, 12, 14, 8, 30));
    }

    public ChennaiWorld(LocalDateTime startTime) {
        this.clock = new SimulatedClock(startTime);
        this.random = new Random(RANDOM_SEED);
        this.notificationLog = new NotificationLog();
        this.customerService = new CustomerService();
        this.captainService = new CaptainService();
        this.fareService = new FareService();
        this.matchingService = new MatchingService(fareService);
        this.paymentService = new PaymentService(random);
        this.earningsService = new EarningsService();
        this.ratingService = new RatingService(captainService);
        List<Notifier> notifiers = List.of(
                new PushNotifier(notificationLog, clock),
                new SmsNotifier(notificationLog, clock)
        );
        this.rideService = new RideService(
                customerService, captainService, fareService,
                matchingService, paymentService, earningsService,
                clock, notifiers, random
        );
    }

    public void seedDefaultWorld() throws CaptainNotEligibleException {
        // Seed 5 customers
        customerService.registerCustomer("Arun Kumar", "+91 98401 11111",
                ChennaiPlaces.EGMORE, "arun@okhdfcbank", Money.of(2000));
        customerService.registerCustomer("Priya Sundaram", "+91 98402 22222",
                ChennaiPlaces.T_NAGAR, "priya@okicici", Money.of(1500));
        customerService.registerCustomer("Vikram Natarajan", "+91 98403 33333",
                ChennaiPlaces.CHENNAI_CENTRAL, "vikram@oksbi", Money.of(500));
        customerService.registerCustomer("Divya Krishnan", "+91 98404 44444",
                ChennaiPlaces.ADYAR, "divya@okaxis", Money.of(1000));
        customerService.registerCustomer("Meena Subramanian", "+91 98405 55555",
                ChennaiPlaces.GUINDY, "meena@okhdfcbank", Money.of(1200));

        // Seed 10 captains (at least 2 per vehicle type)
        // Bikes
        Captain cap1 = captainService.registerCaptain("Murugan K", "+91 98410 10001",
                new Bike("TN-09-AB-1101", "Honda Shine", "Black"));
        cap1.verifyKyc();
        cap1.goOnline(ChennaiPlaces.MYLAPORE, clock.now());

        // Pending KYC captain (never verified)
        captainService.registerCaptain("Karthik V", "+91 98410 10002",
                new Bike("TN-07-CD-2202", "Yamaha FZ", "Blue"));

        // Autos (3 autos: one flagged with low past ratings, one near cash dues limit, one already > 500 dues)
        Captain cap3 = captainService.registerCaptain("Senthil R", "+91 98410 10003",
                new Auto("TN-01-EF-3303", "Bajaj RE", "Yellow"), 60.0, 5, 17, Money.ZERO);
        cap3.verifyKyc();
        cap3.goOnline(ChennaiPlaces.CHENNAI_CENTRAL, clock.now());

        Captain cap4 = captainService.registerCaptain("Kumar P", "+91 98410 10004",
                new Auto("TN-02-GH-4404", "Piaggio Ape", "Yellow"), 60.0, 4, 18, Money.of(485));
        cap4.verifyKyc();
        cap4.goOnline(ChennaiPlaces.T_NAGAR, clock.now());

        Captain cap9 = captainService.registerCaptain("Mani S", "+91 98410 10009",
                new Auto("TN-03-ST-9909", "TVS King", "Green"), 60.0, 4, 19, Money.of(540));
        cap9.verifyKyc();
        cap9.goOnline(ChennaiPlaces.CHROMEPET, clock.now());

        // Cab Economy (3 cabs: one with short preferred trip distance 10 km)
        Captain cap5 = captainService.registerCaptain("Velu M", "+91 98410 10005",
                new CabEconomy("TN-10-JK-5505", "Maruti Dzire", "White"), 10.0);
        cap5.verifyKyc();
        cap5.goOnline(ChennaiPlaces.T_NAGAR, clock.now());

        Captain cap6 = captainService.registerCaptain("Prakash N", "+91 98410 10006",
                new CabEconomy("TN-11-LM-6606", "Hyundai Aura", "Silver"));
        cap6.verifyKyc();
        cap6.goOnline(ChennaiPlaces.GUINDY, clock.now());

        Captain cap7 = captainService.registerCaptain("Dinesh B", "+91 98410 10007",
                new CabEconomy("TN-05-NP-7707", "Tata Tigor", "White"));
        cap7.verifyKyc();
        cap7.goOnline(ChennaiPlaces.EGMORE, clock.now());

        // Cab Premium (2 cabs)
        Captain cap8 = captainService.registerCaptain("Aravind G", "+91 98410 10008",
                new CabPremium("TN-09-QR-8808", "Toyota Innova", "Black"));
        cap8.verifyKyc();
        cap8.goOnline(ChennaiPlaces.GUINDY, clock.now());

        Captain cap10 = captainService.registerCaptain("Rajesh T", "+91 98410 10010",
                new CabPremium("TN-12-UV-1010", "Kia Carens", "Grey"));
        cap10.verifyKyc();
        cap10.goOnline(ChennaiPlaces.ADYAR, clock.now());
    }

    public SimulatedClock getClock() {
        return clock;
    }

    public Random getRandom() {
        return random;
    }

    public NotificationLog getNotificationLog() {
        return notificationLog;
    }

    public CustomerService getCustomerService() {
        return customerService;
    }

    public CaptainService getCaptainService() {
        return captainService;
    }

    public FareService getFareService() {
        return fareService;
    }

    public MatchingService getMatchingService() {
        return matchingService;
    }

    public PaymentService getPaymentService() {
        return paymentService;
    }

    public EarningsService getEarningsService() {
        return earningsService;
    }

    public RatingService getRatingService() {
        return ratingService;
    }

    public RideService getRideService() {
        return rideService;
    }
}
