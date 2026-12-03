package ps.qaryati.api.revisor.reviewrequest.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** A recorded conflict and the content changes whose competing values it represents. */
@Entity
@Table(name = "conflict_cases")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewConflict extends BaseEntity
{
    @Column(name = "village_id", nullable = false, updatable = false)
    private UUID villageId;

    @Column(name = "resolved_by")
    private UUID resolvedBy;

    @Column(name = "conflict_key", nullable = false, length = 500, updatable = false)
    private String conflictKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ConflictStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_type", length = 40)
    private ConflictResolutionType resolutionType;

    @Column(name = "resolution_reason", columnDefinition = "text")
    private String resolutionReason;

    @Column(name = "detected_at", nullable = false, updatable = false)
    private Instant detectedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @ElementCollection
    @CollectionTable(name = "conflict_case_changes", joinColumns = @JoinColumn(name = "conflict_case_id"))
    @Column(name = "content_change_id")
    private Set<UUID> changeIds;

    /**
     * Records the final resolution while leaving the conflict identity and linked changes intact.
     *
     * @param type the selected resolution
     * @param reason the revisor's rationale
     * @param revisorId the assigned revisor
     * @param when the shared resolution time
     */
    public void resolve(ConflictResolutionType type, String reason, UUID revisorId, Instant when)
    {
        resolutionType = type;
        resolutionReason = reason;
        resolvedBy = revisorId;
        resolvedAt = when;
        status = type == ConflictResolutionType.NOT_A_CONFLICT
                ? ConflictStatus.NOT_A_CONFLICT : ConflictStatus.RESOLVED;
    }
}
