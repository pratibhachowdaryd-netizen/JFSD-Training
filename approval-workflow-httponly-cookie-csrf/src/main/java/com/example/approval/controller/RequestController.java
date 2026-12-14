package com.example.approval.controller;

import com.example.approval.dto.common.ApiErrorResponse;
import com.example.approval.dto.common.ApiResponse;
import com.example.approval.dto.common.PageResponseDto;
import com.example.approval.dto.request.CreateRequestDto;
import com.example.approval.dto.request.RequestDecisionDto;
import com.example.approval.dto.request.RequestResponseDto;
import com.example.approval.dto.request.RequestSearchDto;
import com.example.approval.dto.request.UpdateRequestDto;
import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import com.example.approval.model.enums.RequestStatus;
import com.example.approval.security.UserPrincipal;
import com.example.approval.service.RequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/requests")
@SecurityRequirement(name = "csrfToken")
@Tag(name = "Requests", description = "Approval request CRUD, search, and workflow lifecycle transitions")
public class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    @Operation(summary = "Create a DRAFT request",
            description = "Creates a new request in DRAFT status owned by the logged-in user. Requires X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Request created", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Validation failed",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Missing/invalid CSRF token or inactive user",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<ApiResponse<RequestResponseDto>> create(@Valid @RequestBody CreateRequestDto dto,
                                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Request created", requestService.create(dto, principal)));
    }

    @GetMapping
    @Operation(summary = "Search and paginate requests",
            description = "USER sees only own non-deleted requests; REVIEWER and ADMIN see all non-deleted requests with optional filters.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Requests fetched", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid filter enum value",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<PageResponseDto<RequestResponseDto>> search(
            @Parameter(description = "Filter by status") @RequestParam(required = false) RequestStatus status,
            @Parameter(description = "Filter by priority") @RequestParam(required = false) RequestPriority priority,
            @Parameter(description = "Filter by category") @RequestParam(required = false) RequestCategory category,
            @Parameter(description = "Filter by creator userId (REVIEWER/ADMIN)") @RequestParam(required = false) String createdByUserId,
            @Parameter(description = "Filter by assigned reviewerId") @RequestParam(required = false) String assignedReviewerId,
            @Parameter(description = "Zero-based page index") @RequestParam(defaultValue = "0") Integer page,
            @Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = "20") Integer size,
            @AuthenticationPrincipal UserPrincipal principal) {
        RequestSearchDto filter = new RequestSearchDto(
                status, priority, category, createdByUserId, assignedReviewerId, page, size);
        return ApiResponse.success("Requests fetched", requestService.search(filter, principal));
    }

    @GetMapping("/by-user/{userId}")
    @Operation(summary = "List requests by user",
            description = "Returns paginated non-deleted requests created by userId. USER can only query their own userId.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "User requests fetched", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "USER cannot view another user's requests",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<PageResponseDto<RequestResponseDto>> byUser(@PathVariable String userId,
                                                                  @RequestParam(defaultValue = "0") Integer page,
                                                                  @RequestParam(defaultValue = "20") Integer size,
                                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("User requests fetched", requestService.byUser(userId, principal, page, size));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get request by ID",
            description = "Returns one non-deleted request. USER can only view their own request.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Request fetched", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Forbidden",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Request not found or soft-deleted",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<RequestResponseDto> get(@PathVariable String id,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request fetched", requestService.getDto(id, principal));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a DRAFT request",
            description = "Only the creator may update a request while it is in DRAFT status. Requires X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Request updated", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Validation failed or request is not DRAFT",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Only the creator may update, or missing CSRF token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Request not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<RequestResponseDto> update(@PathVariable String id,
                                                  @Valid @RequestBody UpdateRequestDto dto,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request updated", requestService.update(id, dto, principal));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submit a DRAFT request",
            description = "Transitions DRAFT -> PENDING and calculates a 3-day SLA deadline. Creator only. Requires X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Request submitted", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Only DRAFT requests can be submitted",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Only the creator can submit, or missing CSRF token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Request not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<RequestResponseDto> submit(@PathVariable String id,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request submitted", requestService.submit(id, principal));
    }

    @PatchMapping("/{id}/assign/{reviewerId}")
    @Operation(summary = "Assign a reviewer (ADMIN)",
            description = "Assigns an active REVIEWER to the request. ADMIN only. Requires X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Reviewer assigned", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Assignee does not have REVIEWER role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ADMIN role required or missing CSRF token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Request or reviewer not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<RequestResponseDto> assign(@PathVariable String id,
                                                  @PathVariable String reviewerId,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Reviewer assigned", requestService.assign(id, reviewerId, principal));
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve a request (REVIEWER/ADMIN)",
            description = "Transitions PENDING or ESCALATED -> APPROVED. Requires REVIEWER (assigned) or ADMIN, plus X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Request approved", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid workflow state",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Insufficient role/assignment or missing CSRF token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Request not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<RequestResponseDto> approve(@PathVariable String id,
                                                   @Valid @RequestBody(required = false) RequestDecisionDto dto,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request approved", requestService.decide(id, dto, principal, true));
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a request (REVIEWER/ADMIN)",
            description = "Transitions PENDING or ESCALATED -> REJECTED. Requires REVIEWER (assigned) or ADMIN, plus X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Request rejected", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid workflow state",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Insufficient role/assignment or missing CSRF token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Request not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<RequestResponseDto> reject(@PathVariable String id,
                                                  @Valid @RequestBody(required = false) RequestDecisionDto dto,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request rejected", requestService.decide(id, dto, principal, false));
    }

    @PostMapping("/{id}/escalate")
    @Operation(summary = "Escalate an overdue PENDING request (REVIEWER/ADMIN)",
            description = "Transitions PENDING -> ESCALATED if SLA dueAt has passed. Marks SLA breached. Requires X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Request escalated", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Not PENDING or SLA deadline has not passed",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Insufficient role/assignment or missing CSRF token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Request not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<RequestResponseDto> escalate(@PathVariable String id,
                                                    @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request escalated", requestService.escalate(id, principal));
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Close an APPROVED or REJECTED request (ADMIN)",
            description = "Transitions APPROVED or REJECTED -> CLOSED. ADMIN only. Requires X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Request closed", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Only APPROVED or REJECTED requests can be closed",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ADMIN role required or missing CSRF token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Request not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<RequestResponseDto> close(@PathVariable String id,
                                                 @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request closed", requestService.close(id, principal));
    }

    @PostMapping("/{id}/archive")
    @Operation(summary = "Archive a CLOSED request (ADMIN)",
            description = "Marks a CLOSED request as archived=true. ADMIN only. Requires X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Request archived", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Only CLOSED requests can be archived or already archived",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ADMIN role required or missing CSRF token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Request not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<RequestResponseDto> archive(@PathVariable String id,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("Request archived", requestService.archive(id, principal));
    }

    /** Soft delete (DRAFT only). */
    @DeleteMapping("/{id}")
    @Operation(summary = "Soft-delete a DRAFT request",
            description = "Sets deleted=true on a DRAFT request. Creator or ADMIN only. Requires X-XSRF-TOKEN header.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Request soft-deleted", useReturnTypeSchema = true),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Only DRAFT requests can be deleted",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not authenticated",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Creator or ADMIN required, or missing CSRF token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Request not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ApiResponse<String> delete(@PathVariable String id,
                                      @AuthenticationPrincipal UserPrincipal principal) {
        requestService.softDelete(id, principal);
        return ApiResponse.success("Request soft-deleted", id);
    }
}
