package com.ridehailing.exception;

import com.ridehailing.model.common.Money;

/**
 * Thrown when a customer's wallet balance is insufficient to cover a debit.
 */
public class InsufficientWalletBalanceException extends RideHailingException {
    private final Money balance;
    private final Money required;

    public InsufficientWalletBalanceException(Money balance, Money required) {
        super("Insufficient wallet balance: available " + balance + ", required " + required);
        this.balance = balance;
        this.required = required;
    }

    public Money getBalance() {
        return balance;
    }

    public Money getRequired() {
        return required;
    }
}
