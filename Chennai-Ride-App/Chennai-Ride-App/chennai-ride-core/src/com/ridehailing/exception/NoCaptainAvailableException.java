package com.ridehailing.exception;

/**
 * Thrown when no eligible captain accepts a ride offer (or after max rejections).
 */
public class NoCaptainAvailableException extends RideHailingException {
    public NoCaptainAvailableException(String message) {
        super(message);
    }
}
