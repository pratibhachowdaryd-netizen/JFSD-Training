package com.ridehailing.api.controller;

import com.ridehailing.api.dto.ApiErrorResponse;
import com.ridehailing.api.dto.CustomerDtos.CustomerResponse;
import com.ridehailing.api.dto.CustomerDtos.RegisterCustomerRequest;
import com.ridehailing.api.dto.CustomerDtos.WalletBalanceResponse;
import com.ridehailing.api.dto.CustomerDtos.WalletTopUpRequest;
import com.ridehailing.api.dto.RideDtos.RideResponse;
import com.ridehailing.api.service.RideEngineFacade;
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
@RequestMapping("/api/v1/customers")
@Tag(name = "Customers")
public class CustomerController {
    private final RideEngineFacade facade;

    public CustomerController(RideEngineFacade facade) {
        this.facade = facade;
    }

    @PostMapping
    @Operation(summary = "Register a new customer",
            description = "Creates a new Customer with auto-generated CUS-XXXX ID, validated +91 phone, UPI ID, and initial wallet balance.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Customer registered"),
            @ApiResponse(responseCode = "400", description = "Validation error",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<CustomerResponse> registerCustomer(@Valid @RequestBody RegisterCustomerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(facade.registerCustomer(request));
    }

    @GetMapping
    @Operation(summary = "List all registered customers")
    public List<CustomerResponse> listCustomers() {
        return facade.listCustomers();
    }

    @GetMapping("/{customerId}")
    @Operation(summary = "Get customer profile by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Customer found"),
            @ApiResponse(responseCode = "404", description = "Customer not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public CustomerResponse getCustomer(@PathVariable String customerId) {
        return facade.getCustomer(customerId);
    }

    @PostMapping("/{customerId}/wallet/top-up")
    @Operation(summary = "Top up customer wallet",
            description = "Adds between ₹1.00 and ₹10,000.00 to the customer's wallet balance.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Wallet topped up"),
            @ApiResponse(responseCode = "400", description = "Invalid amount (> ₹10,000 or non-positive)",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Customer not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public WalletBalanceResponse topUpWallet(@PathVariable String customerId,
                                             @Valid @RequestBody WalletTopUpRequest request) {
        return facade.topUpWallet(customerId, request);
    }

    @GetMapping("/{customerId}/wallet")
    @Operation(summary = "Get customer wallet balance and outstanding fees")
    public WalletBalanceResponse getWalletBalance(@PathVariable String customerId) {
        return facade.getWalletBalance(customerId);
    }

    @GetMapping("/{customerId}/rides")
    @Operation(summary = "Get customer ride history")
    public List<RideResponse> getCustomerRideHistory(@PathVariable String customerId) {
        return facade.getCustomerRideHistory(customerId);
    }
}
