package com.ridehailing.service;

import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.payment.UpiPayment;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;

import java.util.HashSet;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Processes ride payments polymorphically via {@link Payable#pay} without instanceof checks.
 */
public class PaymentService {
    private final Random random;
    private final Set<String> outageBankHandles = new HashSet<>();

    public PaymentService(Random random) {
        this.random = Objects.requireNonNull(random, "Random generator cannot be null");
    }

    public void setBankOutage(String bankHandle, boolean active) {
        Objects.requireNonNull(bankHandle, "Bank handle cannot be null");
        String normalized = bankHandle.trim().toLowerCase();
        if (active) {
            outageBankHandles.add(normalized);
        } else {
            outageBankHandles.remove(normalized);
        }
    }

    public boolean isBankInOutage(String bankHandle) {
        if (bankHandle == null) return false;
        return outageBankHandles.contains(bankHandle.trim().toLowerCase());
    }

    public Payable createPayable(PaymentMethod method, Customer customer, Captain captain) {
        Objects.requireNonNull(method, "Payment method cannot be null");
        Objects.requireNonNull(customer, "Customer cannot be null");
        Objects.requireNonNull(captain, "Captain cannot be null");
        return switch (method) {
            case UPI -> new UpiPayment(customer, random, isBankInOutage(customer.getUpiBankHandle()));
            case CASH -> new CashPayment(captain);
            case WALLET -> new WalletPayment(customer);
        };
    }

    /**
     * Executes payment via dynamic dispatch on {@link Payable}. Never uses instanceof.
     */
    public Payable processPayment(Ride ride, PaymentMethod method) throws RideHailingException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        Objects.requireNonNull(method, "Payment method cannot be null");
        if (ride.getStatus() == RideStatus.COMPLETED) {
            throw new InvalidRideStatusException(
                    "Ride " + ride.getId() + " is already completed and cannot be paid twice");
        }
        if (ride.getStatus() != RideStatus.IN_PROGRESS && ride.getStatus() != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException(
                    "Cannot process payment for ride " + ride.getId() + " in status " + ride.getStatus());
        }
        if (ride.getReceipt() == null) {
            throw new IllegalStateException("Ride " + ride.getId() + " has no FareReceipt");
        }

        Payable payable = createPayable(method, ride.getRequest().getCustomer(), ride.getCaptain());
        PaymentStatus status = payable.pay(ride.getReceipt().getTotal());
        if (status == PaymentStatus.FAILED) {
            return payable;
        }
        return payable;
    }
}
