package com.ridehailing.api.controller;

import com.ridehailing.api.dto.ApiErrorResponse;
import com.ridehailing.api.dto.CaptainDtos.CaptainRatingResponse;
import com.ridehailing.api.dto.CustomerDtos.CustomerResponse;
import com.ridehailing.api.dto.RideDtos.BookRideRequest;
import com.ridehailing.api.dto.RideDtos.CancelRideRequest;
import com.ridehailing.api.dto.RideDtos.ChangeDestinationRequest;
import com.ridehailing.api.dto.RideDtos.FareEstimateRequest;
import com.ridehailing.api.dto.RideDtos.FareEstimateResponse;
import com.ridehailing.api.dto.RideDtos.PaymentRequest;
import com.ridehailing.api.dto.RideDtos.PaymentResultResponse;
import com.ridehailing.api.dto.RideDtos.RateRideRequest;
import com.ridehailing.api.dto.RideDtos.RideResponse;
import com.ridehailing.api.dto.RideDtos.StartRideRequest;
import com.ridehailing.api.dto.RideDtos.VerifyOtpRequest;
import com.ridehailing.api.dto.RideDtos.VerifyOtpResponse;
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
@RequestMapping("/api/v1/rides")
@Tag(name = "Rides")
public class RideController {
    private final RideEngineFacade facade;

    public RideController(RideEngineFacade facade) {
        this.facade = facade;
    }

    @PostMapping("/estimates")
    @Operation(summary = "Get fare estimates for all vehicle types",
            description = "Computes distance, ETA, surge multiplier, GST, and total fare for Bike, Auto, Cab Economy, and Cab Premium.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estimates calculated"),
            @ApiResponse(responseCode = "400", description = "Pickup or drop outside Chennai Metro service area",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public List<FareEstimateResponse> estimateFares(@Valid @RequestBody FareEstimateRequest request)
            throws RideHailingException {
        return facade.estimateFares(request);
    }

    @PostMapping
    @Operation(summary = "Book a new ride",
            description = "Validates service area, trip distance (0.5-60 km), active/pending rides, seat capacity, proximity, and coupon.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Ride booked in REQUESTED status"),
            @ApiResponse(responseCode = "400", description = "Invalid booking parameters or out of service area",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Customer already has an active or payment-pending ride",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<RideResponse> bookRide(@Valid @RequestBody BookRideRequest request)
            throws RideHailingException {
        return ResponseEntity.status(HttpStatus.CREATED).body(facade.bookRide(request));
    }

    @GetMapping
    @Operation(summary = "List all rides in the system")
    public List<RideResponse> listRides() {
        return facade.listRides();
    }

    @GetMapping("/{rideId}")
    @Operation(summary = "Get ride details and timeline by ID")
    public RideResponse getRide(@PathVariable String rideId) {
        return facade.getRide(rideId);
    }

    @PostMapping("/{rideId}/dispatch")
    @Operation(summary = "Match and assign nearest eligible captain",
            description = "Evaluates all 6 matching rules within 7.5 km, handles rejections (max 3), and assigns captain.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Captain assigned"),
            @ApiResponse(responseCode = "409", description = "No captain available or invalid ride status",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public RideResponse dispatchRide(@PathVariable String rideId) throws RideHailingException {
        return facade.dispatchRide(rideId);
    }

    @PostMapping("/{rideId}/arrive")
    @Operation(summary = "Mark captain arrived at pickup",
            description = "Enforces simulated-clock ETA (no teleporting) and 100 m pickup proximity.")
    public RideResponse captainArrives(@PathVariable String rideId) throws RideHailingException {
        return facade.captainArrives(rideId);
    }

    @PostMapping("/{rideId}/verify-otp")
    @Operation(summary = "Verify customer OTP before starting ride",
            description = "Checks whether the provided 4-digit OTP matches the ride's OTP without exposing it.")
    public VerifyOtpResponse verifyOtp(@PathVariable String rideId,
                                       @Valid @RequestBody VerifyOtpRequest request) throws RideHailingException {
        return facade.verifyOtp(rideId, request.otp());
    }

    @PostMapping("/{rideId}/start")
    @Operation(summary = "Start the ride after OTP verification",
            description = "Verifies OTP (3 wrong attempts auto-cancels the ride) and transitions to IN_PROGRESS.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ride started"),
            @ApiResponse(responseCode = "400", description = "Invalid OTP (includes attemptsLeft)",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Invalid ride status",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public RideResponse startRide(@PathVariable String rideId,
                                  @Valid @RequestBody StartRideRequest request) throws RideHailingException {
        return facade.startRide(rideId, request.otp());
    }

    @PostMapping("/{rideId}/change-destination")
    @Operation(summary = "Change drop destination mid-trip",
            description = "Allowed once per IN_PROGRESS ride; updates route from current en-route position.")
    public RideResponse changeDestination(@PathVariable String rideId,
                                          @Valid @RequestBody ChangeDestinationRequest request)
            throws RideHailingException {
        return facade.changeDestination(rideId, request);
    }

    @PostMapping("/{rideId}/end-early")
    @Operation(summary = "End trip early at current position",
            description = "Prorates distance/time to current position, generates receipt, and processes payment.")
    public PaymentResultResponse endEarly(@PathVariable String rideId) throws RideHailingException {
        return facade.endRideEarly(rideId);
    }

    @PostMapping("/{rideId}/complete")
    @Operation(summary = "Complete ride at destination and process requested payment",
            description = "Enforces ETA (no teleporting), builds immutable FareReceipt, and collects payment.")
    public PaymentResultResponse completeRide(@PathVariable String rideId) throws RideHailingException {
        return facade.completeRide(rideId);
    }

    @PostMapping("/{rideId}/pay")
    @Operation(summary = "Complete/pay a ride using UPI, Cash, or Wallet",
            description = "Processes payment via polymorphic Payable dispatch; failures transition ride to PAYMENT_PENDING.")
    public PaymentResultResponse payRide(@PathVariable String rideId,
                                         @Valid @RequestBody PaymentRequest request) throws RideHailingException {
        return facade.payRide(rideId, request.paymentMethod());
    }

    @PostMapping("/{rideId}/retry-payment")
    @Operation(summary = "Retry payment for a PAYMENT_PENDING ride",
            description = "Allows switching payment method (e.g., UPI outage -> Cash/Wallet) to complete the ride.")
    public PaymentResultResponse retryPayment(@PathVariable String rideId,
                                              @Valid @RequestBody PaymentRequest request) throws RideHailingException {
        return facade.retryPayment(rideId, request.paymentMethod());
    }

    @PostMapping("/{rideId}/cancel")
    @Operation(summary = "Cancel a ride (Customer cancellation or Captain no-show)",
            description = "Applies free 2-minute window, late-cancel fee, or 5-minute no-show fee as an OutstandingFee.")
    public RideResponse cancelRide(@PathVariable String rideId,
                                   @Valid @RequestBody CancelRideRequest request) throws RideHailingException {
        return facade.cancelRide(rideId, request);
    }

    @PostMapping("/{rideId}/rate-captain")
    @Operation(summary = "Customer rates captain (1-5 stars) for a COMPLETED ride")
    public CaptainRatingResponse rateCaptain(@PathVariable String rideId,
                                             @Valid @RequestBody RateRideRequest request) throws RideHailingException {
        return facade.rateCaptain(rideId, request.stars());
    }

    @PostMapping("/{rideId}/rate-customer")
    @Operation(summary = "Captain rates customer (1-5 stars) for a COMPLETED ride")
    public CustomerResponse rateCustomer(@PathVariable String rideId,
                                         @Valid @RequestBody RateRideRequest request) throws RideHailingException {
        return facade.rateCustomer(rideId, request.stars());
    }
}
