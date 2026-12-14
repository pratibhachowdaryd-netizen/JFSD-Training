package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;

import java.util.Objects;
import java.util.Random;

/**
 * UPI payment implementation. Declares no checked exceptions (narrower than Payable.pay).
 * Fails cleanly when the customer's UPI bank is experiencing an outage.
 */
public final class UpiPayment implements Payable {
    private final Customer customer;
    private final Random random;
    private final boolean bankInOutage;
    private PaymentStatus status;
    private String resultMessage;
    private String referenceId;

    public UpiPayment(Customer customer, Random random, boolean bankInOutage) {
        this.customer = Objects.requireNonNull(customer, "Customer cannot be null");
        this.random = Objects.requireNonNull(random, "Random cannot be null");
        this.bankInOutage = bankInOutage;
        this.status = PaymentStatus.NOT_ATTEMPTED;
        this.resultMessage = "Not attempted";
    }

    @Override
    public PaymentStatus pay(Money amount) {
        Objects.requireNonNull(amount, "Payment amount cannot be null");
        if (this.status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object has already been used");
        }
        if (bankInOutage) {
            this.status = PaymentStatus.FAILED;
            this.resultMessage = "UPI bank outage for @" + customer.getUpiBankHandle()
                    + " (" + customer.getUpiId() + ")";
            return PaymentStatus.FAILED;
        }
        StringBuilder ref = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            ref.append(random.nextInt(10));
        }
        this.referenceId = ref.toString();
        this.status = PaymentStatus.SUCCESS;
        this.resultMessage = "UPI payment of " + amount + " succeeded (Ref: " + referenceId + ")";
        return PaymentStatus.SUCCESS;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.UPI;
    }

    @Override
    public PaymentStatus status() {
        return status;
    }

    @Override
    public String resultMessage() {
        return resultMessage;
    }

    public String getReferenceId() {
        return referenceId;
    }
}
