package com.approvalflow.entity;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import com.approvalflow.enums.RequestCategory;
import com.approvalflow.enums.RequestPriority;

@Document(collection = "requests")
public class ApprovalRequest {

    @Id
    private String id;

    private String requestNo;
    private String title;
    private String description;

    private RequestCategory category;
    private RequestPriority priority;

    // Kept as String for compatibility with the existing service.
    private String status;

    // Existing fields retained for old MongoDB records.
    private String createdBy;
    private String reviewedBy;

    // New workflow fields.
    private UserSnapshot createdBySnapshot;
    private UserSnapshot assignedReviewer;

    private Instant submittedAt;
    private SlaInfo sla;
    private Instant escalatedAt;
    private Decision decision;

    private Instant closedAt;

    private boolean archived;
    private Instant archivedAt;

    private boolean deleted;
    private Instant deletedAt;

    private List<HistoryEntry> history = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private int version;

    public ApprovalRequest() {
        this.status = "DRAFT";
        this.history = new ArrayList<>();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        this.version = 0;
    }

    public ApprovalRequest(String title, String description, String createdBy) {
        this();
        this.title = title;
        this.description = description;
        this.createdBy = createdBy;
        this.status = "PENDING";
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRequestNo() {
        return requestNo;
    }

    public void setRequestNo(String requestNo) {
        this.requestNo = requestNo;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public RequestCategory getCategory() {
        return category;
    }

    public void setCategory(RequestCategory category) {
        this.category = category;
    }

    public RequestPriority getPriority() {
        return priority;
    }

    public void setPriority(RequestPriority priority) {
        this.priority = priority;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(String reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public UserSnapshot getCreatedBySnapshot() {
        return createdBySnapshot;
    }

    public void setCreatedBySnapshot(UserSnapshot createdBySnapshot) {
        this.createdBySnapshot = createdBySnapshot;
    }

    public UserSnapshot getAssignedReviewer() {
        return assignedReviewer;
    }

    public void setAssignedReviewer(UserSnapshot assignedReviewer) {
        this.assignedReviewer = assignedReviewer;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }

    public SlaInfo getSla() {
        return sla;
    }

    public void setSla(SlaInfo sla) {
        this.sla = sla;
    }

    public Instant getEscalatedAt() {
        return escalatedAt;
    }

    public void setEscalatedAt(Instant escalatedAt) {
        this.escalatedAt = escalatedAt;
    }

    public Decision getDecision() {
        return decision;
    }

    public void setDecision(Decision decision) {
        this.decision = decision;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(Instant closedAt) {
        this.closedAt = closedAt;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public void setArchivedAt(Instant archivedAt) {
        this.archivedAt = archivedAt;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(Instant deletedAt) {
        this.deletedAt = deletedAt;
    }

    public List<HistoryEntry> getHistory() {
        return history;
    }

    public void setHistory(List<HistoryEntry> history) {
        this.history = history;
    }

    public void addHistory(HistoryEntry entry) {
        if (this.history == null) {
            this.history = new ArrayList<>();
        }
        this.history.add(entry);
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    // Embedded creator/reviewer snapshot.
    public static class UserSnapshot {
        private String userId;
        private String name;

        public UserSnapshot() {
        }

        public UserSnapshot(String userId, String name) {
            this.userId = userId;
            this.name = name;
        }

        public String getUserId() {
            return userId;
        }

        public void setUserId(String userId) {
            this.userId = userId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }

    // Embedded SLA details.
    public static class SlaInfo {
        private Instant dueAt;
        private boolean breached;
        private Instant breachedAt;

        public SlaInfo() {
        }

        public Instant getDueAt() {
            return dueAt;
        }

        public void setDueAt(Instant dueAt) {
            this.dueAt = dueAt;
        }

        public boolean isBreached() {
            return breached;
        }

        public void setBreached(boolean breached) {
            this.breached = breached;
        }

        public Instant getBreachedAt() {
            return breachedAt;
        }

        public void setBreachedAt(Instant breachedAt) {
            this.breachedAt = breachedAt;
        }
    }

    // Embedded decision details.
    public static class Decision {
        private String outcome;
        private DecisionActor by;
        private String reason;
        private Instant at;

        public Decision() {
        }

        public String getOutcome() {
            return outcome;
        }

        public void setOutcome(String outcome) {
            this.outcome = outcome;
        }

        public DecisionActor getBy() {
            return by;
        }

        public void setBy(DecisionActor by) {
            this.by = by;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public Instant getAt() {
            return at;
        }

        public void setAt(Instant at) {
            this.at = at;
        }
    }

    // Person who performed a decision or workflow action.
    public static class DecisionActor {
        private String userId;
        private String name;
        private String role;

        public DecisionActor() {
        }

        public DecisionActor(String userId, String name, String role) {
            this.userId = userId;
            this.name = name;
            this.role = role;
        }

        public String getUserId() {
            return userId;
        }

        public void setUserId(String userId) {
            this.userId = userId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getRole() {
            return role;
        }

        public void setRole(String role) {
            this.role = role;
        }
    }

    // Embedded workflow history.
    public static class HistoryEntry {
        private String action;
        private String fromStatus;
        private String toStatus;
        private DecisionActor performedBy;
        private String remarks;
        private Instant at;

        public HistoryEntry() {
        }

        public HistoryEntry(String action, String fromStatus,
                            String toStatus, DecisionActor performedBy,
                            String remarks, Instant at) {
            this.action = action;
            this.fromStatus = fromStatus;
            this.toStatus = toStatus;
            this.performedBy = performedBy;
            this.remarks = remarks;
            this.at = at;
        }

        public String getAction() {
            return action;
        }

        public void setAction(String action) {
            this.action = action;
        }

        public String getFromStatus() {
            return fromStatus;
        }

        public void setFromStatus(String fromStatus) {
            this.fromStatus = fromStatus;
        }

        public String getToStatus() {
            return toStatus;
        }

        public void setToStatus(String toStatus) {
            this.toStatus = toStatus;
        }

        public DecisionActor getPerformedBy() {
            return performedBy;
        }

        public void setPerformedBy(DecisionActor performedBy) {
            this.performedBy = performedBy;
        }

        public String getRemarks() {
            return remarks;
        }

        public void setRemarks(String remarks) {
            this.remarks = remarks;
        }

        public Instant getAt() {
            return at;
        }

        public void setAt(Instant at) {
            this.at = at;
        }
    }
}
