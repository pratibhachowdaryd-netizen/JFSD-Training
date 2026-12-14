package com.ridehailing.exception;

/**
 * Thrown when pickup or drop location is outside the Chennai Metro service area.
 */
public class OutOfServiceAreaException extends RideHailingException {
    public OutOfServiceAreaException(String message) {
        super(message);
    }
}
