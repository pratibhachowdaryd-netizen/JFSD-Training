package com.approvalflow.controller;

import com.approvalflow.entity.ApprovalRequest;
import com.approvalflow.service.ApprovalRequestService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/requests")
@CrossOrigin(origins = "*")
public class ApprovalRequestController {

    private final ApprovalRequestService service;

    public ApprovalRequestController(ApprovalRequestService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestParam String email,
                                    @RequestBody Map<String, String> body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                service.createRequest(body.get("title"), body.get("description"), email));
    }

    @GetMapping
    public ResponseEntity<?> all() {
        return ResponseEntity.ok(service.getAllRequests());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> one(@PathVariable String id) {
        return ResponseEntity.ok(service.getRequestById(id));
    }

    @GetMapping("/my")
    public ResponseEntity<?> mine(@RequestParam String email) {
        return ResponseEntity.ok(service.getRequestsByUser(email));
    }

    @GetMapping("/by-user/{userId}")
    public ResponseEntity<?> byUser(@PathVariable String userId) {
        return ResponseEntity.ok(service.getRequestsByUserId(userId));
    }

    @RequestMapping(value = "/{id}/submit", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<?> submit(@PathVariable String id,
                                    @RequestParam String reviewerEmail) {
        return ResponseEntity.ok(service.submitRequest(id, reviewerEmail));
    }

    @RequestMapping(value = "/{id}/approve", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<?> approve(@PathVariable String id,
                                     @RequestParam String reviewerEmail,
                                     @RequestBody(required = false) Map<String, String> body) {
        return ResponseEntity.ok(service.approveRequest(
                id, reviewerEmail, body == null ? "" : body.getOrDefault("reason", "")));
    }

    @RequestMapping(value = "/{id}/reject", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<?> reject(@PathVariable String id,
                                    @RequestParam String reviewerEmail,
                                    @RequestBody(required = false) Map<String, String> body) {
        return ResponseEntity.ok(service.rejectRequest(
                id, reviewerEmail, body == null ? "" : body.getOrDefault("reason", "")));
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<?> close(@PathVariable String id, @RequestParam String email) {
        return ResponseEntity.ok(service.closeRequest(id, email));
    }

    @PostMapping("/{id}/archive")
    public ResponseEntity<?> archive(@PathVariable String id, @RequestParam String email) {
        return ResponseEntity.ok(service.archiveRequest(id, email));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable String id, @RequestParam String email) {
        return ResponseEntity.ok(service.deleteRequest(id, email));
    }

    @PostMapping("/{id}/escalate")
    public ResponseEntity<?> escalate(@PathVariable String id, @RequestParam String email) {
        return ResponseEntity.ok(service.escalateRequest(id, email));
    }
}
