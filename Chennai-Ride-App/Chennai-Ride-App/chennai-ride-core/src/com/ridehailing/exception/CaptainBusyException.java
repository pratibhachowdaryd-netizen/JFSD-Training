package com.ridehailing.exception;

/**
 * Thrown when a captain attempts an action while busy on a ride or unavailable for offers.
 */
public class CaptainBusyException extends RideHailingException {
    public CaptainBusyException(String message) {
        super(message);
    }
}
