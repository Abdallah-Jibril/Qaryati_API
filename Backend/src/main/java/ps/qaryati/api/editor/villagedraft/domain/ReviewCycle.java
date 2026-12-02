package ps.qaryati.api.editor.villagedraft.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.time.Instant;
import java.util.UUID;

/** A numbered review of one submitted content request. */
@Entity
@Table(name = "review_cycles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewCycle extends BaseEntity
{
    @Column(name = "request_id", nullable = false, updatable = false)
    private UUID requestId;

    @Column(name = "cycle_number", nullable = false, updatable = false)
    private int cycleNumber;

    @Column(name = "reviewer_id", nullable = false)
    private UUID reviewerId;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(length = 20)
    private String decision;

    @Column(name = "decision_reason", columnDefinition = "text")
    private String decisionReason;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "snapshot_hash", updatable = false)
    private String snapshotHash;

    /**
     * Records approval on the cycle without changing any submitted snapshot fields.
     *
     * @param comment the optional review comment
     * @param when the time of the decision
     */
    public void recordApproval(String comment, Instant when)
    {
        recordDecision("APPROVED", comment, when);
    }

    /**
     * Records rejection and its required reason on the existing cycle.
     *
     * @param comment the revisor's explanation
     * @param when the time of rejection
     */
    public void recordRejection(String comment, Instant when)
    {
        recordDecision("REJECTED", comment, when);
    }

    /**
     * Updates the decision fields while preserving the cycle's snapshot.
     *
     * @param outcome the final cycle status and decision
     * @param comment the reviewer's explanation
     * @param when the decision timestamp
     */
    private void recordDecision(String outcome, String comment, Instant when)
    {
        status = outcome;
        decision = outcome;
        decisionReason = comment;
        decidedAt = when;
    }
}
