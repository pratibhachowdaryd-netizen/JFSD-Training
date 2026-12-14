package com.ridehailing.exception;

/**
 * Thrown when a ride booking request violates business rules (distance, seats, coupon, pickup distance).
 */
public class InvalidBookingException extends RideHailingException {
    public InvalidBookingException(String message) {
        super(message);
    }
}
