package com.ridehailing.exception;

/**
 * Thrown when a customer attempts to book a new ride while having an unpaid ride in PAYMENT_PENDING.
 */
public class PaymentPendingException extends RideHailingException {
    public PaymentPendingException(String message) {
        super(message);
    }
}
