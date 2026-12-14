package com.ridehailing.api.controller;

import com.ridehailing.api.dto.ApiErrorResponse;
import com.ridehailing.api.dto.CaptainDtos.CaptainRatingResponse;
import com.ridehailing.api.dto.CaptainDtos.CaptainResponse;
import com.ridehailing.api.dto.CaptainDtos.GoOnlineRequest;
import com.ridehailing.api.dto.CaptainDtos.RegisterCaptainRequest;
import com.ridehailing.api.dto.ReportDtos.DayEarningsResponse;
import com.ridehailing.api.service.RideEngineFacade;
import com.ridehailing.exception.RideHailingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/captains")
@Tag(name = "Captains")
public class CaptainController {
    private final RideEngineFacade facade;

    public CaptainController(RideEngineFacade facade) {
        this.facade = facade;
    }

    @PostMapping
    @Operation(summary = "Register a new captain and vehicle",
            description = "Creates a Captain in KYC_PENDING status with a Tamil Nadu registered Vehicle.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Captain registered"),
            @ApiResponse(responseCode = "400", description = "Invalid input or malformed TN plate",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<CaptainResponse> registerCaptain(@Valid @RequestBody RegisterCaptainRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(facade.registerCaptain(request));
    }

    @GetMapping
    @Operation(summary = "List all captains")
    public List<CaptainResponse> listCaptains() {
        return facade.listCaptains();
    }

    @GetMapping("/{captainId}")
    @Operation(summary = "Get captain profile by ID")
    public CaptainResponse getCaptain(@PathVariable String captainId) {
        return facade.getCaptain(captainId);
    }

    @PostMapping("/{captainId}/verify-kyc")
    @Operation(summary = "Verify captain KYC",
            description = "Transitions captain from KYC_PENDING to OFFLINE so they can go online.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "KYC verified"),
            @ApiResponse(responseCode = "409", description = "Captain is not in KYC_PENDING state",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public CaptainResponse verifyKyc(@PathVariable String captainId) {
        return facade.verifyCaptainKyc(captainId);
    }

    @PostMapping("/{captainId}/online")
    @Operation(summary = "Bring captain online at a location",
            description = "Transitions captain from OFFLINE to AVAILABLE at the provided Chennai location.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Captain is now AVAILABLE"),
            @ApiResponse(responseCode = "409", description = "Captain not eligible to go online",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public CaptainResponse goOnline(@PathVariable String captainId,
                                    @Valid @RequestBody GoOnlineRequest request) throws RideHailingException {
        return facade.goOnline(captainId, request);
    }

    @PostMapping("/{captainId}/offline")
    @Operation(summary = "Take captain offline",
            description = "Transitions captain to OFFLINE unless currently ON_RIDE.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Captain is now OFFLINE"),
            @ApiResponse(responseCode = "409", description = "Captain is currently on a ride",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public CaptainResponse goOffline(@PathVariable String captainId) throws RideHailingException {
        return facade.goOffline(captainId);
    }

    @PostMapping("/{captainId}/settle-dues")
    @Operation(summary = "Settle captain cash dues",
            description = "Clears outstanding platform dues owed by the captain from cash collections.")
    public CaptainResponse settleDues(@PathVariable String captainId) {
        return facade.settleCaptainDues(captainId);
    }

    @GetMapping("/{captainId}/earnings")
    @Operation(summary = "Get captain daily earnings ledger")
    public List<DayEarningsResponse> getCaptainEarnings(@PathVariable String captainId) {
        return facade.getCaptainEarnings(captainId);
    }

    @GetMapping("/{captainId}/ratings")
    @Operation(summary = "Get captain rating summary and flagged status")
    public CaptainRatingResponse getCaptainRatings(@PathVariable String captainId) {
        return facade.getCaptainRatings(captainId);
    }
}
