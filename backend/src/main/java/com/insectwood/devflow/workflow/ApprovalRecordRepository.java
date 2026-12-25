package com.insectwood.devflow.workflow;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Insert and read only. */
interface ApprovalRecordRepository extends Repository<ApprovalRecord, UUID> {

    ApprovalRecord save(ApprovalRecord record);

    /** By round, then the submission, then the steps. */
    @Query("""
            SELECT r FROM ApprovalRecord r WHERE r.deliverableId = :deliverableId
            ORDER BY r.roundNo, r.stepNo NULLS FIRST
            """)
    List<ApprovalRecord> findHistory(UUID deliverableId);

    /** Who approved one step of one round. */
    @Query("""
            SELECT r.actorId FROM ApprovalRecord r
            WHERE r.deliverableId = :deliverableId AND r.roundNo = :roundNo AND r.stepNo = :stepNo
                AND r.action = com.insectwood.devflow.workflow.ApprovalAction.APPROVE
            """)
    Optional<UUID> findApprover(UUID deliverableId, int roundNo, int stepNo);

    /** The comment of the rejection that ended one round; a round is rejected at most once. */
    @Query("""
            SELECT r.comment FROM ApprovalRecord r
            WHERE r.deliverableId = :deliverableId AND r.roundNo = :roundNo
                AND r.action = com.insectwood.devflow.workflow.ApprovalAction.REJECT
            """)
    Optional<String> findRejectionComment(UUID deliverableId, int roundNo);
}
