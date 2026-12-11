package com.approvalflow.service;

import com.approvalflow.entity.ApprovalRequest;
import com.approvalflow.entity.User;
import com.approvalflow.enums.RequestCategory;
import com.approvalflow.enums.RequestPriority;
import com.approvalflow.repository.RequestRepository;
import com.approvalflow.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class ApprovalRequestService {

    private final RequestRepository requestRepository;
    private final UserRepository userRepository;

    public ApprovalRequestService(RequestRepository requestRepository,
                                  UserRepository userRepository) {
        this.requestRepository = requestRepository;
        this.userRepository = userRepository;
    }

    private User findUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + email));
        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new IllegalArgumentException("User account is inactive");
        }
        return user;
    }

    private ApprovalRequest findRequest(String id) {
        ApprovalRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Request not found: " + id));
        if (request.isDeleted()) {
            throw new IllegalArgumentException("Request has been deleted");
        }
        return request;
    }

    private ApprovalRequest.DecisionActor actor(User user) {
        ApprovalRequest.DecisionActor actor = new ApprovalRequest.DecisionActor();
        actor.setUserId(user.getId());
        actor.setName(user.getName());
        actor.setRole(user.getRole());
        return actor;
    }

    private void addHistory(ApprovalRequest request, String action,
                            String from, String to, User user, String remarks) {
        ApprovalRequest.HistoryEntry entry = new ApprovalRequest.HistoryEntry();
        entry.setAction(action);
        entry.setFromStatus(from);
        entry.setToStatus(to);
        entry.setPerformedBy(actor(user));
        entry.setRemarks(remarks);
        entry.setAt(Instant.now());
        request.addHistory(entry);
    }

    public ApprovalRequest createRequest(String title, String description, String createdByEmail) {
        User creator = findUser(createdByEmail);
        if (!"USER".equalsIgnoreCase(creator.getRole())) {
            throw new IllegalArgumentException("Only USER accounts can create requests");
        }
        if (title == null || title.isBlank() || description == null || description.isBlank()) {
            throw new IllegalArgumentException("Title and description are required");
        }

        ApprovalRequest request = new ApprovalRequest();
        request.setRequestNo("REQ-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase());
        request.setTitle(title);
        request.setDescription(description);
        request.setCategory(RequestCategory.GENERAL);
        request.setPriority(RequestPriority.MEDIUM);
        request.setCreatedBy(creator.getEmail());

        ApprovalRequest.UserSnapshot snapshot =
                new ApprovalRequest.UserSnapshot(creator.getId(), creator.getName());
        request.setCreatedBySnapshot(snapshot);
        request.setStatus("DRAFT");
        request.setCreatedAt(LocalDateTime.now());
        request.setUpdatedAt(LocalDateTime.now());
        addHistory(request, "CREATED", null, "DRAFT", creator, "Request created");
        return requestRepository.save(request);
    }

    public ApprovalRequest submitRequest(String id, String reviewerEmail) {
        ApprovalRequest request = findRequest(id);
        User reviewer = findUser(reviewerEmail);

        if (!"REVIEWER".equalsIgnoreCase(reviewer.getRole())
                && !"ADMIN".equalsIgnoreCase(reviewer.getRole())) {
            throw new IllegalArgumentException("Only reviewers or admins can receive requests");
        }
        if (!"DRAFT".equals(request.getStatus())) {
            throw new IllegalArgumentException("Only DRAFT requests can be submitted");
        }

        ApprovalRequest.UserSnapshot assigned =
                new ApprovalRequest.UserSnapshot(reviewer.getId(), reviewer.getName());
        request.setAssignedReviewer(assigned);
        request.setStatus("PENDING");
        request.setSubmittedAt(Instant.now());

        ApprovalRequest.SlaInfo sla = new ApprovalRequest.SlaInfo();
        sla.setDueAt(Instant.now().plusSeconds(24 * 60 * 60));
        sla.setBreached(false);
        request.setSla(sla);

        request.setUpdatedAt(LocalDateTime.now());
        request.setVersion(request.getVersion() + 1);
        addHistory(request, "SUBMITTED", "DRAFT", "PENDING", reviewer, "Request submitted for review");
        return requestRepository.save(request);
    }

    public List<ApprovalRequest> getAllRequests() {
        return requestRepository.findByDeletedFalse();
    }

    public ApprovalRequest getRequestById(String id) {
        return findRequest(id);
    }

    public List<ApprovalRequest> getRequestsByUser(String email) {
        return requestRepository.findByCreatedBy(email);
    }

    public List<ApprovalRequest> getRequestsByUserId(String userId) {
        return requestRepository.findByCreatedBySnapshotUserIdAndDeletedFalse(userId);
    }

    public ApprovalRequest approveRequest(String id, String reviewerEmail, String reason) {
        return decide(id, reviewerEmail, "APPROVED", reason);
    }

    public ApprovalRequest rejectRequest(String id, String reviewerEmail, String reason) {
        return decide(id, reviewerEmail, "REJECTED", reason);
    }

    private ApprovalRequest decide(String id, String reviewerEmail,
                                   String outcome, String reason) {
        ApprovalRequest request = findRequest(id);
        User reviewer = findUser(reviewerEmail);

        if (!"REVIEWER".equalsIgnoreCase(reviewer.getRole())
                && !"ADMIN".equalsIgnoreCase(reviewer.getRole())) {
            throw new IllegalArgumentException("Only reviewers or admins can decide requests");
        }
        if (!"PENDING".equals(request.getStatus())
                && !"ESCALATED".equals(request.getStatus())) {
            throw new IllegalArgumentException("Request is not awaiting review");
        }

        ApprovalRequest.UserSnapshot assigned = request.getAssignedReviewer();
        if (assigned != null && !reviewer.getId().equals(assigned.getUserId())
                && !"ADMIN".equalsIgnoreCase(reviewer.getRole())) {
            throw new IllegalArgumentException("Request is assigned to another reviewer");
        }

        String oldStatus = request.getStatus();
        request.setStatus(outcome);
        request.setReviewedBy(reviewer.getEmail());
        request.setUpdatedAt(LocalDateTime.now());
        request.setVersion(request.getVersion() + 1);

        ApprovalRequest.Decision decision = new ApprovalRequest.Decision();
        decision.setOutcome(outcome);
        decision.setBy(actor(reviewer));
        decision.setReason(reason);
        decision.setAt(Instant.now());
        request.setDecision(decision);

        addHistory(request, outcome, oldStatus, outcome, reviewer, reason);
        return requestRepository.save(request);
    }

    public ApprovalRequest closeRequest(String id, String email) {
        ApprovalRequest request = findRequest(id);
        User user = findUser(email);
        if (!"APPROVED".equals(request.getStatus())
                && !"REJECTED".equals(request.getStatus())) {
            throw new IllegalArgumentException("Only approved or rejected requests can be closed");
        }
        String old = request.getStatus();
        request.setStatus("CLOSED");
        request.setClosedAt(Instant.now());
        request.setUpdatedAt(LocalDateTime.now());
        addHistory(request, "CLOSED", old, "CLOSED", user, "Request closed");
        return requestRepository.save(request);
    }

    public ApprovalRequest archiveRequest(String id, String email) {
        ApprovalRequest request = findRequest(id);
        User user = findUser(email);
        request.setArchived(true);
        request.setArchivedAt(Instant.now());
        request.setUpdatedAt(LocalDateTime.now());
        addHistory(request, "ARCHIVED", request.getStatus(), request.getStatus(), user, "Request archived");
        return requestRepository.save(request);
    }

    public ApprovalRequest deleteRequest(String id, String email) {
        ApprovalRequest request = findRequest(id);
        User user = findUser(email);
        if (!"DRAFT".equals(request.getStatus()) && !request.isArchived()) {
            throw new IllegalArgumentException("Only draft or archived requests can be deleted");
        }
        request.setDeleted(true);
        request.setDeletedAt(Instant.now());
        request.setUpdatedAt(LocalDateTime.now());
        addHistory(request, "DELETED", request.getStatus(), request.getStatus(), user, "Soft deleted");
        return requestRepository.save(request);
    }

    public ApprovalRequest escalateRequest(String id, String email) {
        ApprovalRequest request = findRequest(id);
        User reviewer = findUser(email);
        if (!"REVIEWER".equalsIgnoreCase(reviewer.getRole())
                && !"ADMIN".equalsIgnoreCase(reviewer.getRole())) {
            throw new IllegalArgumentException("Only reviewers or admins can escalate");
        }
        if (!"PENDING".equals(request.getStatus()) || request.getSla() == null
                || request.getSla().getDueAt() == null
                || request.getSla().getDueAt().isAfter(Instant.now())) {
            throw new IllegalArgumentException("Request is not overdue");
        }

        request.getSla().setBreached(true);
        request.getSla().setBreachedAt(Instant.now());
        request.setStatus("ESCALATED");
        request.setEscalatedAt(Instant.now());
        request.setUpdatedAt(LocalDateTime.now());
        addHistory(request, "ESCALATED", "PENDING", "ESCALATED", reviewer, "SLA breached");
        return requestRepository.save(request);
    }
}
