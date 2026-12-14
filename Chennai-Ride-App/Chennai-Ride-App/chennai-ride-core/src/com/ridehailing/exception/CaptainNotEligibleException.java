package com.ridehailing.exception;

/**
 * Thrown when a captain does not meet eligibility criteria (e.g., KYC pending, wrong status, vehicle mismatch).
 */
public class CaptainNotEligibleException extends RideHailingException {
    public CaptainNotEligibleException(String message) {
        super(message);
    }
}
