package com.ridehailing.model.payment;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Money;

/**
 * Payment strategy interface enabling polymorphic payment processing via dynamic dispatch.
 */
public interface Payable {
    PaymentStatus pay(Money amount) throws RideHailingException;

    PaymentMethod method();

    PaymentStatus status();

    String resultMessage();
}
