package com.ridehailing.api.exception;

import com.ridehailing.api.dto.ApiErrorResponse;
import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.exception.PaymentPendingException;
import com.ridehailing.exception.RideHailingException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DemoAccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleDemoDenied(DemoAccessDeniedException ex, HttpServletRequest req) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", ex.getMessage(), req.getRequestURI(), List.of());
    }

    @ExceptionHandler(OutOfServiceAreaException.class)
    public ResponseEntity<ApiErrorResponse> handleOutOfArea(OutOfServiceAreaException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "OUT_OF_SERVICE_AREA", ex.getMessage(), req.getRequestURI(), List.of());
    }

    @ExceptionHandler(InvalidBookingException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidBooking(InvalidBookingException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "INVALID_BOOKING", ex.getMessage(), req.getRequestURI(), List.of());
    }

    @ExceptionHandler(InvalidOtpException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidOtp(InvalidOtpException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "INVALID_OTP", ex.getMessage(), req.getRequestURI(),
                List.of("attemptsLeft=" + ex.getAttemptsLeft()));
    }

    @ExceptionHandler(InsufficientWalletBalanceException.class)
    public ResponseEntity<ApiErrorResponse> handleInsufficientWallet(
            InsufficientWalletBalanceException ex, HttpServletRequest req) {
        return build(HttpStatus.PAYMENT_REQUIRED, "INSUFFICIENT_WALLET_BALANCE", ex.getMessage(),
                req.getRequestURI(),
                List.of("balance=" + ex.getBalance(), "required=" + ex.getRequired()));
    }

    @ExceptionHandler({
            ActiveRideExistsException.class,
            PaymentPendingException.class,
            InvalidRideStatusException.class,
            CaptainBusyException.class,
            CaptainNotEligibleException.class,
            NoCaptainAvailableException.class
    })
    public ResponseEntity<ApiErrorResponse> handleConflict(RideHailingException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, ex.getClass().getSimpleName().toUpperCase(),
                ex.getMessage(), req.getRequestURI(), List.of());
    }

    @ExceptionHandler(RideHailingException.class)
    public ResponseEntity<ApiErrorResponse> handleGenericDomain(RideHailingException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "DOMAIN_ERROR", ex.getMessage(), req.getRequestURI(), List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .toList();
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "Request validation failed", req.getRequestURI(), details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleMalformedJson(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST",
                "Invalid JSON payload or enum value", req.getRequestURI(), List.of());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArg(IllegalArgumentException ex, HttpServletRequest req) {
        String msg = ex.getMessage() == null ? "Invalid argument" : ex.getMessage();
        HttpStatus status = msg.toLowerCase().contains("not found") ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST;
        String code = status == HttpStatus.NOT_FOUND ? "NOT_FOUND" : "BAD_REQUEST";
        return build(status, code, msg, req.getRequestURI(), List.of());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalState(IllegalStateException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "INVALID_STATE", ex.getMessage(), req.getRequestURI(), List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, HttpServletRequest req) {
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                ex.getClass().getSimpleName() + ": " + ex.getMessage(), req.getRequestURI(), List.of());
    }

    private ResponseEntity<ApiErrorResponse> build(HttpStatus status, String code, String message,
                                                   String path, List<String> details) {
        ApiErrorResponse body = new ApiErrorResponse(LocalDateTime.now(), status.value(), code, message, path, details);
        return ResponseEntity.status(status).body(body);
    }
}
