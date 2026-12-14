package com.ridehailing.api.controller;

import com.ridehailing.api.dto.ReportDtos.ClockAdvanceRequest;
import com.ridehailing.api.dto.ReportDtos.DevOtpResponse;
import com.ridehailing.api.dto.ReportDtos.UpiOutageRequest;
import com.ridehailing.api.exception.DemoAccessDeniedException;
import com.ridehailing.api.service.RideEngineFacade;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/dev")
@Tag(name = "Dev & Simulation Tools")
public class DevToolsController {
    private final RideEngineFacade facade;
    private final boolean otpEndpointEnabled;
    private final String adminKey;

    public DevToolsController(
            RideEngineFacade facade,
            @Value("${app.dev.otp-endpoint-enabled:true}") boolean otpEndpointEnabled,
            @Value("${app.dev.admin-key:chennai-dev-otp-key}") String adminKey) {
        this.facade = facade;
        this.otpEndpointEnabled = otpEndpointEnabled;
        this.adminKey = adminKey;
    }

    @GetMapping("/clock")
    @Operation(summary = "Get current simulated clock timestamp")
    public Map<String, LocalDateTime> getClock() {
        return Map.of("currentTime", facade.getClockTime());
    }

    @PostMapping("/clock/advance")
    @Operation(summary = "Advance simulated clock by minutes",
            description = "Used to simulate travel time, ETA arrival, 5-minute no-show wait, or night hours.")
    public Map<String, LocalDateTime> advanceClock(@Valid @RequestBody ClockAdvanceRequest request) {
        return Map.of("currentTime", facade.advanceClockMinutes(request.minutes()));
    }

    @PostMapping("/upi-outage")
    @Operation(summary = "Toggle UPI bank outage for testing payment failure and retry")
    public Map<String, Object> setUpiOutage(@Valid @RequestBody UpiOutageRequest request) {
        facade.setUpiBankOutage(request.bankHandle(), request.active());
        return Map.of("bankHandle", request.bankHandle().toLowerCase(), "outageActive", request.active());
    }

    @GetMapping("/rides/{rideId}/otp")
    @SecurityRequirement(name = "DemoAdminKey")
    @Operation(summary = "Protected dev/demo OTP lookup",
            description = "Requires header X-Demo-Key (default: chennai-dev-otp-key) so internal OTPs are never exposed publicly.")
    public DevOtpResponse getOtpForDemo(
            @PathVariable String rideId,
            @RequestHeader(value = "X-Demo-Key", required = false) String providedKey) {
        if (!otpEndpointEnabled) {
            throw new DemoAccessDeniedException("Dev OTP endpoint is disabled");
        }
        if (providedKey == null || !adminKey.equals(providedKey)) {
            throw new DemoAccessDeniedException("Missing or invalid X-Demo-Key header");
        }
        return facade.inspectOtpForDemo(rideId);
    }
}
