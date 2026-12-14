package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;

import java.util.Objects;

/**
 * Cash payment collected directly by the captain. Declares no checked exceptions.
 */
public final class CashPayment implements Payable {
    private final Captain captain;
    private PaymentStatus status;
    private String resultMessage;

    public CashPayment(Captain captain) {
        this.captain = Objects.requireNonNull(captain, "Captain cannot be null");
        this.status = PaymentStatus.NOT_ATTEMPTED;
        this.resultMessage = "Not attempted";
    }

    @Override
    public PaymentStatus pay(Money amount) {
        Objects.requireNonNull(amount, "Payment amount cannot be null");
        if (this.status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object has already been used");
        }
        this.status = PaymentStatus.SUCCESS;
        this.resultMessage = "Cash " + amount + " collected by captain "
                + captain.getName() + " (" + captain.getId() + ")";
        return PaymentStatus.SUCCESS;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.CASH;
    }

    @Override
    public PaymentStatus status() {
        return status;
    }

    @Override
    public String resultMessage() {
        return resultMessage;
    }
}
