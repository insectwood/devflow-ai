package com.insectwood.devflow.workflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.insectwood.devflow.project.DeliverableStatus;
import com.insectwood.devflow.project.DeliverableType;
import com.insectwood.devflow.project.ProjectException;
import org.junit.jupiter.api.Test;

/** REQ-007: the transition table of the detail design (TC-073). */
class DeliverableTests {

    private static final int STEPS = 3;

    private final UUID actor = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    @Test
    void tc073_aNewDeliverableIsADraftOfRoundOne() {
        assertState(draft(), DeliverableStatus.DRAFT, 1, null);
    }

    @Test
    void tc073_submittingADraftStartsStepOne() {
        Deliverable deliverable = draft();

        deliverable.submit();

        assertState(deliverable, DeliverableStatus.IN_REVIEW, 1, 1);
    }

    @Test
    void tc073_approvalsAdvanceAndTheLastOneApproves() {
        Deliverable deliverable = inReview();

        deliverable.approve(actor, null, STEPS);
        assertState(deliverable, DeliverableStatus.IN_REVIEW, 1, 2);
        deliverable.approve(other, actor, STEPS);
        assertState(deliverable, DeliverableStatus.IN_REVIEW, 1, 3);
        deliverable.approve(actor, other, STEPS);
        assertState(deliverable, DeliverableStatus.APPROVED, 1, null);
    }

    @Test
    void tc073_thePreviousApproverCannotApprove() {
        Deliverable deliverable = inReview();
        deliverable.approve(actor, null, STEPS);

        assertRefused(() -> deliverable.approve(actor, actor, STEPS), ApprovalException.Reason.SEGREGATION_OF_DUTIES);
        assertState(deliverable, DeliverableStatus.IN_REVIEW, 1, 2);
    }

    @Test
    void tc073_aRejectionReturnsToDraftInANewRound() {
        Deliverable deliverable = inReview();
        deliverable.approve(actor, null, STEPS);

        deliverable.reject();

        assertState(deliverable, DeliverableStatus.DRAFT, 2, null);
    }

    @Test
    void tc073_aDraftCannotBeApprovedOrRejected() {
        Deliverable deliverable = draft();

        assertRefused(() -> deliverable.approve(actor, null, STEPS), ApprovalException.Reason.NOT_IN_REVIEW);
        assertRefused(deliverable::reject, ApprovalException.Reason.NOT_IN_REVIEW);
        assertState(deliverable, DeliverableStatus.DRAFT, 1, null);
    }

    @Test
    void tc073_anApprovedDeliverableCannotChange() {
        Deliverable deliverable = inReview();
        deliverable.approve(actor, null, 1);

        assertRefused(() -> deliverable.approve(other, null, 1), ApprovalException.Reason.NOT_IN_REVIEW);
        assertRefused(deliverable::reject, ApprovalException.Reason.NOT_IN_REVIEW);
        assertLocked(deliverable::submit);
        assertState(deliverable, DeliverableStatus.APPROVED, 1, null);
    }

    @Test
    void tc073_aDeliverableInReviewCannotBeSubmittedAgain() {
        Deliverable deliverable = inReview();

        assertLocked(deliverable::submit);
        assertState(deliverable, DeliverableStatus.IN_REVIEW, 1, 1);
    }

    private static Deliverable draft() {
        return new Deliverable(UUID.randomUUID(), DeliverableType.REQUIREMENTS);
    }

    private static Deliverable inReview() {
        Deliverable deliverable = draft();
        deliverable.submit();
        return deliverable;
    }

    private static void assertState(Deliverable deliverable, DeliverableStatus status, int round, Integer step) {
        assertThat(deliverable.getStatus()).isEqualTo(status);
        assertThat(deliverable.getRoundNo()).isEqualTo(round);
        assertThat(deliverable.getCurrentStep()).isEqualTo(step);
    }

    private static void assertRefused(Runnable operation, ApprovalException.Reason reason) {
        assertThatThrownBy(operation::run).isInstanceOfSatisfying(ApprovalException.class,
                e -> assertThat(e.getReason()).isEqualTo(reason));
    }

    private static void assertLocked(Runnable operation) {
        assertThatThrownBy(operation::run).isInstanceOfSatisfying(ProjectException.class,
                e -> assertThat(e.getReason()).isEqualTo(ProjectException.Reason.DELIVERABLE_LOCKED));
    }
}
