package com.ridehailing.model.payment;

/**
 * Supported payment instruments on the Chennai Ride platform.
 */
public enum PaymentMethod {
    UPI("UPI"),
    CASH("Cash"),
    WALLET("Wallet");

    private final String displayName;

    PaymentMethod(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isDigital() {
        return this == UPI || this == WALLET;
    }
}
