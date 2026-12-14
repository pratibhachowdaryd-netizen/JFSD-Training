package com.ridehailing.api.controller;

import com.ridehailing.api.dto.CaptainDtos.CaptainRatingResponse;
import com.ridehailing.api.dto.ReportDtos.EarningsReportResponse;
import com.ridehailing.api.dto.ReportDtos.NotificationEntryResponse;
import com.ridehailing.api.service.RideEngineFacade;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reports & Notifications")
public class ReportController {
    private final RideEngineFacade facade;

    public ReportController(RideEngineFacade facade) {
        this.facade = facade;
    }

    @GetMapping("/ratings/leaderboard")
    @Operation(summary = "Get captain leaderboard",
            description = "Captains ranked by average rating descending, then rating count descending.")
    public List<CaptainRatingResponse> getLeaderboard() {
        return facade.getLeaderboard();
    }

    @GetMapping("/ratings/flagged")
    @Operation(summary = "List flagged captains (< 4.0 stars with at least 5 ratings)")
    public List<CaptainRatingResponse> getFlaggedCaptains() {
        return facade.getFlaggedCaptains();
    }

    @GetMapping("/reports/earnings")
    @Operation(summary = "Get end-of-day earnings and reconciliation report",
            description = "Returns per-captain earnings, platform commission (20%), GST (5%), cash vs digital totals, and booksBalanced check.")
    public EarningsReportResponse getEarningsReport() {
        return facade.getEarningsReport();
    }

    @GetMapping("/notifications")
    @Operation(summary = "Get all recorded notifications across Push and SMS channels")
    public List<NotificationEntryResponse> getAllNotifications() {
        return facade.getAllNotifications();
    }

    @GetMapping("/notifications/users/{userId}")
    @Operation(summary = "Get notification history for a specific customer or captain")
    public List<NotificationEntryResponse> getUserNotifications(@PathVariable String userId) {
        return facade.getUserNotifications(userId);
    }
}
