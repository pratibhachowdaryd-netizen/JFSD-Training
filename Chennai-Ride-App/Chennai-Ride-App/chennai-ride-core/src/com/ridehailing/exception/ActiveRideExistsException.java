package com.ridehailing.exception;

/**
 * Thrown when a customer attempts to book a new ride while another ride is still active.
 */
public class ActiveRideExistsException extends RideHailingException {
    public ActiveRideExistsException(String message) {
        super(message);
    }
}
