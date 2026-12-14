package com.ridehailing.model.user;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Customer entity holding UPI ID, wallet balance, unmodifiable ride history,
 * outstanding cancellation/no-show fees, and redeemed coupon tracking.
 */
public class Customer extends User {
    public static final Money MAX_TOP_UP = Money.of(10_000);
    private static int nextId = 1001;

    private final String upiId;
    private Money walletBalance;
    private final List<Ride> rideHistory;
    private final List<OutstandingFee> outstandingFees;
    private final Set<String> usedCoupons;

    public Customer(String name, String phone, Location initialLocation, String upiId) {
        this(name, phone, initialLocation, upiId, Money.ZERO);
    }

    public Customer(String name, String phone, Location initialLocation, String upiId, Money initialWallet) {
        super(generateId(), name, phone, initialLocation);
        if (upiId == null || upiId.isBlank() || !upiId.contains("@")
                || upiId.startsWith("@") || upiId.endsWith("@")) {
            throw new IllegalArgumentException("UPI ID must be valid and contain '@': " + upiId);
        }
        this.upiId = upiId.trim();
        this.walletBalance = Objects.requireNonNull(initialWallet, "Initial wallet balance cannot be null");
        this.rideHistory = new ArrayList<>();
        this.outstandingFees = new ArrayList<>();
        this.usedCoupons = new HashSet<>();
    }

    private static synchronized String generateId() {
        return "CUS-" + (nextId++);
    }

    @Override
    public String getRole() {
        return "CUSTOMER";
    }

    public String getUpiId() {
        return upiId;
    }

    public String getUpiBankHandle() {
        int idx = upiId.indexOf('@');
        return upiId.substring(idx + 1).toLowerCase();
    }

    public Money getWalletBalance() {
        return walletBalance;
    }

    public void updateLocation(Location newLocation) {
        moveTo(newLocation);
    }

    public void topUpWallet(Money amount) {
        Objects.requireNonNull(amount, "Top-up amount cannot be null");
        if (amount.isZero()) {
            throw new IllegalArgumentException("Top-up amount must be positive");
        }
        if (amount.isGreaterThan(MAX_TOP_UP)) {
            throw new IllegalArgumentException(
                    "Single wallet top-up cannot exceed " + MAX_TOP_UP + ": " + amount);
        }
        this.walletBalance = this.walletBalance.plus(amount);
    }

    public void debitWallet(Money amount) throws InsufficientWalletBalanceException {
        Objects.requireNonNull(amount, "Debit amount cannot be null");
        if (amount.isZero()) {
            return;
        }
        if (this.walletBalance.isLessThan(amount)) {
            throw new InsufficientWalletBalanceException(this.walletBalance, amount);
        }
        this.walletBalance = this.walletBalance.minus(amount);
    }

    public void addRideToHistory(Ride ride) {
        Objects.requireNonNull(ride, "Ride cannot be null");
        this.rideHistory.add(ride);
    }

    public List<Ride> getRideHistory() {
        return Collections.unmodifiableList(rideHistory);
    }

    public void addOutstandingFee(OutstandingFee fee) {
        Objects.requireNonNull(fee, "Outstanding fee cannot be null");
        this.outstandingFees.add(fee);
    }

    public List<OutstandingFee> getOutstandingFees() {
        return Collections.unmodifiableList(outstandingFees);
    }

    public Money getTotalOutstandingFees() {
        Money total = Money.ZERO;
        for (OutstandingFee fee : outstandingFees) {
            total = total.plus(fee.getAmount());
        }
        return total;
    }

    public List<OutstandingFee> consumeOutstandingFees() {
        if (outstandingFees.isEmpty()) {
            return List.of();
        }
        List<OutstandingFee> consumed = new ArrayList<>(outstandingFees);
        outstandingFees.clear();
        return Collections.unmodifiableList(consumed);
    }

    public boolean hasUsedCoupon(String couponCode) {
        if (couponCode == null || couponCode.isBlank()) {
            return false;
        }
        return usedCoupons.contains(couponCode.trim().toUpperCase());
    }

    public void markCouponUsed(String couponCode) {
        if (couponCode != null && !couponCode.isBlank()) {
            usedCoupons.add(couponCode.trim().toUpperCase());
        }
    }

    public Set<String> getUsedCoupons() {
        return Collections.unmodifiableSet(usedCoupons);
    }
}
