package com.ridehailing.service;

import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Handles bidirectional ride ratings, captain leaderboard sorting, and flagged captain detection.
 */
public class RatingService {
    private static final Comparator<Captain> LEADERBOARD_COMPARATOR = new Comparator<>() {
        @Override
        public int compare(Captain a, Captain b) {
            int avgCmp = Double.compare(b.getAverageRating(), a.getAverageRating());
            if (avgCmp != 0) {
                return avgCmp;
            }
            int countCmp = Integer.compare(b.getRatingCount(), a.getRatingCount());
            if (countCmp != 0) {
                return countCmp;
            }
            return a.getId().compareTo(b.getId());
        }
    };

    private final CaptainService captainService;

    public RatingService(CaptainService captainService) {
        this.captainService = Objects.requireNonNull(captainService, "CaptainService cannot be null");
    }

    public void rateCaptain(Ride ride, Customer byCustomer, int stars) throws InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        Objects.requireNonNull(byCustomer, "Customer cannot be null");
        if (!ride.getRequest().getCustomer().equals(byCustomer)) {
            throw new IllegalArgumentException("Only the ride's customer can rate the captain");
        }
        ride.markCustomerRatedCaptain();
        ride.getCaptain().receiveRating(stars);
    }

    public void rateCustomer(Ride ride, Captain byCaptain, int stars) throws InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        if (ride.getStatus() != com.ridehailing.model.ride.RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Only COMPLETED rides can be rated (status: " + ride.getStatus() + ")");
        }
        Objects.requireNonNull(byCaptain, "Captain cannot be null");
        if (ride.getCaptain() == null || !ride.getCaptain().equals(byCaptain)) {
            throw new IllegalArgumentException("Only the assigned captain can rate the customer");
        }
        ride.markCaptainRatedCustomer();
        ride.getRequest().getCustomer().receiveRating(stars);
    }

    public List<Captain> leaderboard() {
        List<Captain> sorted = new ArrayList<>(captainService.getAllCaptains());
        sorted.sort(LEADERBOARD_COMPARATOR);
        return sorted;
    }

    public List<Captain> flaggedCaptains() {
        List<Captain> flagged = new ArrayList<>();
        for (Captain captain : captainService.getAllCaptains()) {
            if (captain.isFlagged()) {
                flagged.add(captain);
            }
        }
        return flagged;
    }
}
