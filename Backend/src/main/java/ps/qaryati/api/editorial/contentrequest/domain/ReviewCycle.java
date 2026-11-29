package ps.qaryati.api.editorial.contentrequest.domain;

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

    /**
     * Records approval on the cycle without changing any submitted snapshot fields.
     *
     * @param comment the optional review comment
     * @param when the time of the decision
     */
    public void recordApproval(String comment, Instant when)
    {
        status = "APPROVED";
        decision = status;
        decisionReason = comment;
        decidedAt = when;
    }
}
