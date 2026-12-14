package com.ridehailing.exception;

/**
 * Thrown when an operation is attempted on a ride in an invalid lifecycle status.
 */
public class InvalidRideStatusException extends RideHailingException {
    public InvalidRideStatusException(String message) {
        super(message);
    }
}
