package com.example.approval.service;

import com.example.approval.dto.common.PageResponseDto;
import com.example.approval.dto.request.CreateRequestDto;
import com.example.approval.dto.request.RequestDecisionDto;
import com.example.approval.dto.request.RequestResponseDto;
import com.example.approval.dto.request.RequestSearchDto;
import com.example.approval.dto.request.UpdateRequestDto;
import com.example.approval.exception.BadRequestException;
import com.example.approval.exception.ForbiddenException;
import com.example.approval.exception.ResourceNotFoundException;
import com.example.approval.model.ApprovalRequest;
import com.example.approval.model.User;
import com.example.approval.model.enums.DecisionOutcome;
import com.example.approval.model.enums.HistoryAction;
import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import com.example.approval.model.enums.RequestStatus;
import com.example.approval.model.enums.Role;
import com.example.approval.repository.RequestRepository;
import com.example.approval.repository.UserRepository;
import com.example.approval.security.UserPrincipal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RequestServiceTest {

    @Mock
    private RequestRepository requests;

    @Mock
    private UserRepository users;

    private RequestService service;
    private User regularUser;
    private User otherUser;
    private User reviewer;
    private User admin;

    @BeforeEach
    void setUp() {
        service = new RequestService(requests, users, new RequestNumberService());

        regularUser = makeUser("u1", "Asha Nair", "asha@approvalflow.test", Role.USER, true);
        otherUser = makeUser("u2", "Karthik Raj", "karthik@approvalflow.test", Role.USER, true);
        reviewer = makeUser("r1", "Ravi Kumar", "ravi.reviewer@approvalflow.test", Role.REVIEWER, true);
        admin = makeUser("a1", "Priya Sharma", "admin@approvalflow.test", Role.ADMIN, true);
    }

    @Test
    void fullWorkflowCreateSubmitAssignApproveCloseArchive() {
        when(users.findById("u1")).thenReturn(Optional.of(regularUser));
        when(users.findById("a1")).thenReturn(Optional.of(admin));
        when(users.findById("r1")).thenReturn(Optional.of(reviewer));
        when(requests.save(any(ApprovalRequest.class))).thenAnswer(inv -> {
            ApprovalRequest ar = inv.getArgument(0);
            if (ar.getId() == null) {
                ar.setId("req1");
            }
            return ar;
        });

        RequestResponseDto created = service.create(
                new CreateRequestDto("Laptop", "New laptop", RequestCategory.IT, RequestPriority.HIGH),
                new UserPrincipal(regularUser));
        assertEquals(RequestStatus.DRAFT, created.status());
        assertEquals("u1", created.createdBy().userId());
        assertEquals(1, created.history().size());
        assertEquals(HistoryAction.CREATED, created.history().get(0).action());

        ApprovalRequest stored = toEntity(created);
        when(requests.findById("req1")).thenReturn(Optional.of(stored));

        RequestResponseDto updated = service.update("req1",
                new UpdateRequestDto("Laptop Pro", "Updated desc", RequestCategory.IT, RequestPriority.CRITICAL),
                new UserPrincipal(regularUser));
        assertEquals("Laptop Pro", updated.title());

        RequestResponseDto submitted = service.submit("req1", new UserPrincipal(regularUser));
        assertEquals(RequestStatus.PENDING, submitted.status());
        assertNotNull(submitted.submittedAt());
        assertNotNull(submitted.sla());
        assertFalse(submitted.sla().breached());
        long hours = Duration.between(submitted.submittedAt(), submitted.sla().dueAt()).toHours();
        assertEquals(72, hours);

        RequestResponseDto assigned = service.assign("req1", "r1", new UserPrincipal(admin));
        assertEquals("r1", assigned.assignedReviewer().userId());

        RequestResponseDto approved = service.decide("req1", new RequestDecisionDto("Budget OK"),
                new UserPrincipal(reviewer), true);
        assertEquals(RequestStatus.APPROVED, approved.status());
        assertEquals(DecisionOutcome.APPROVED, approved.decision().outcome());

        RequestResponseDto closed = service.close("req1", new UserPrincipal(admin));
        assertEquals(RequestStatus.CLOSED, closed.status());
        assertNotNull(closed.closedAt());

        RequestResponseDto archived = service.archive("req1", new UserPrincipal(admin));
        assertTrue(archived.archived());
        assertNotNull(archived.archivedAt());
        assertEquals(6, archived.history().size());
    }

    @Test
    void rejectAndEscalateRulesWorkCorrectly() {
        ApprovalRequest req = new ApprovalRequest();
        req.setId("req2");
        req.setStatus(RequestStatus.PENDING);
        req.setCreatedBy(new ApprovalRequest.UserSnapshot("u1", "Asha Nair"));
        req.setSla(new ApprovalRequest.SlaInfo(Instant.now().plus(Duration.ofDays(2)), false, null));

        when(users.findById("r1")).thenReturn(Optional.of(reviewer));
        when(requests.findById("req2")).thenReturn(Optional.of(req));
        when(requests.save(any(ApprovalRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(BadRequestException.class,
                () -> service.escalate("req2", new UserPrincipal(reviewer)));

        req.getSla().setDueAt(Instant.now().minus(Duration.ofHours(1)));
        RequestResponseDto escalated = service.escalate("req2", new UserPrincipal(reviewer));
        assertEquals(RequestStatus.ESCALATED, escalated.status());
        assertTrue(escalated.sla().breached());

        RequestResponseDto rejected = service.decide("req2", new RequestDecisionDto("Over budget"),
                new UserPrincipal(reviewer), false);
        assertEquals(RequestStatus.REJECTED, rejected.status());
        assertEquals(DecisionOutcome.REJECTED, rejected.decision().outcome());
    }

    @Test
    void permissionsAndInvalidTransitionsAreEnforced() {
        ApprovalRequest draft = new ApprovalRequest();
        draft.setId("req3");
        draft.setStatus(RequestStatus.DRAFT);
        draft.setCreatedBy(new ApprovalRequest.UserSnapshot("u1", "Asha Nair"));

        when(users.findById("u1")).thenReturn(Optional.of(regularUser));
        when(users.findById("u2")).thenReturn(Optional.of(otherUser));
        when(users.findById("r1")).thenReturn(Optional.of(reviewer));
        when(requests.findById("req3")).thenReturn(Optional.of(draft));

        assertThrows(ForbiddenException.class,
                () -> service.getDto("req3", new UserPrincipal(otherUser)));
        assertThrows(ForbiddenException.class,
                () -> service.submit("req3", new UserPrincipal(otherUser)));
        assertThrows(BadRequestException.class,
                () -> service.decide("req3", null, new UserPrincipal(reviewer), true));
        assertThrows(ForbiddenException.class,
                () -> service.close("req3", new UserPrincipal(reviewer)));
        assertThrows(ForbiddenException.class,
                () -> service.assign("req3", "r1", new UserPrincipal(regularUser)));

        when(requests.save(any(ApprovalRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        service.softDelete("req3", new UserPrincipal(regularUser));
        assertTrue(draft.getDeleted());
        assertThrows(ResourceNotFoundException.class,
                () -> service.getDto("req3", new UserPrincipal(regularUser)));
    }

    @Test
    void searchFiltersDeletedAndRestrictsRegularUserToOwnRequests() {
        ApprovalRequest r1 = new ApprovalRequest();
        r1.setId("1");
        r1.setStatus(RequestStatus.PENDING);
        r1.setCreatedBy(new ApprovalRequest.UserSnapshot("u1", "Asha Nair"));
        r1.setCreatedAt(Instant.now());

        ApprovalRequest r2 = new ApprovalRequest();
        r2.setId("2");
        r2.setStatus(RequestStatus.PENDING);
        r2.setCreatedBy(new ApprovalRequest.UserSnapshot("u2", "Karthik Raj"));
        r2.setCreatedAt(Instant.now());

        ApprovalRequest r3 = new ApprovalRequest();
        r3.setId("3");
        r3.setStatus(RequestStatus.DRAFT);
        r3.setDeleted(true);
        r3.setCreatedBy(new ApprovalRequest.UserSnapshot("u1", "Asha Nair"));

        when(users.findById("u1")).thenReturn(Optional.of(regularUser));
        when(users.findById("a1")).thenReturn(Optional.of(admin));
        when(requests.findAll()).thenReturn(List.of(r1, r2, r3));

        PageResponseDto<RequestResponseDto> userPage = service.search(
                new RequestSearchDto(null, null, null, null, null, 0, 20),
                new UserPrincipal(regularUser));
        assertEquals(1, userPage.totalElements());
        assertEquals("1", userPage.content().get(0).id());

        PageResponseDto<RequestResponseDto> adminPage = service.search(
                new RequestSearchDto(null, null, null, null, null, 0, 20),
                new UserPrincipal(admin));
        assertEquals(2, adminPage.totalElements());
    }

    private static User makeUser(String id, String name, String email, Role role, boolean active) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        u.setActive(active);
        return u;
    }

    private static ApprovalRequest toEntity(RequestResponseDto dto) {
        ApprovalRequest r = new ApprovalRequest();
        r.setId(dto.id());
        r.setRequestNo(dto.requestNo());
        r.setTitle(dto.title());
        r.setDescription(dto.description());
        r.setCategory(dto.category());
        r.setPriority(dto.priority());
        r.setStatus(dto.status());
        r.setCreatedBy(new ApprovalRequest.UserSnapshot(dto.createdBy().userId(), dto.createdBy().name()));
        r.setVersion(dto.version());
        r.setCreatedAt(dto.createdAt());
        r.setUpdatedAt(dto.updatedAt());
        r.setHistory(new java.util.ArrayList<>(List.of(
                new ApprovalRequest.HistoryEntry(HistoryAction.CREATED, null, RequestStatus.DRAFT,
                        new ApprovalRequest.DecisionActor("u1", "Asha Nair", com.example.approval.model.enums.ActorRole.USER),
                        null, dto.createdAt()))));
        return r;
    }
}
