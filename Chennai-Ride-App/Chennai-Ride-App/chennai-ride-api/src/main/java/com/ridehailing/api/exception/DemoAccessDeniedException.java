package com.ridehailing.api.exception;

public class DemoAccessDeniedException extends RuntimeException {
    public DemoAccessDeniedException(String message) {
        super(message);
    }
}
