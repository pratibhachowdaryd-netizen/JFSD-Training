package com.ridehailing.exception;

/**
 * Thrown when an incorrect OTP is entered to start a ride; tracks remaining attempts.
 */
public class InvalidOtpException extends RideHailingException {
    private final int attemptsLeft;

    public InvalidOtpException(int attemptsLeft, String message) {
        super(message);
        this.attemptsLeft = attemptsLeft;
    }

    public int getAttemptsLeft() {
        return attemptsLeft;
    }
}
