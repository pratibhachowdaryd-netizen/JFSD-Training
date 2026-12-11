
package com.approvalflow.repository;

import com.approvalflow.entity.ApprovalRequest;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface RequestRepository extends MongoRepository<ApprovalRequest, String> {

    List<ApprovalRequest> findByCreatedBy(String createdBy);

    List<ApprovalRequest> findByStatus(String status);

    Optional<ApprovalRequest> findByRequestNo(String requestNo);

    boolean existsByRequestNo(String requestNo);

    @Query("{ '$or': [ { 'deleted': false }, { 'deleted': { '$exists': false } }, { 'deleted': null } ] }")
    List<ApprovalRequest> findByDeletedFalse();

    @Query("{ 'createdBySnapshot.userId': ?0, '$or': [ { 'deleted': false }, { 'deleted': { '$exists': false } }, { 'deleted': null } ] }")
    List<ApprovalRequest> findByCreatedBySnapshotUserIdAndDeletedFalse(String userId);

    List<ApprovalRequest> findByStatusAndDeletedFalse(String status);

    List<ApprovalRequest> findByAssignedReviewerUserIdAndDeletedFalse(
            String reviewerId);

    List<ApprovalRequest> findByCreatedBySnapshotUserId(String userId);

    List<ApprovalRequest> findByAssignedReviewerUserIdAndStatus(
            String reviewerId, String status);

    List<ApprovalRequest> findAllByDeletedIsNullOrDeletedFalse();
}
