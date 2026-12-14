package com.ridehailing.model.user;

/**
 * Lifecycle status of a Captain on the platform.
 */
public enum CaptainStatus {
    KYC_PENDING(false),
    OFFLINE(false),
    AVAILABLE(true),
    ON_RIDE(false);

    private final boolean availableForOffers;

    CaptainStatus(boolean availableForOffers) {
        this.availableForOffers = availableForOffers;
    }

    public boolean canReceiveOffers() {
        return availableForOffers;
    }
}
