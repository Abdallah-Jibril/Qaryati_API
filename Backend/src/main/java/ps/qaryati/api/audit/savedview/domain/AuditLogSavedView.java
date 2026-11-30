package ps.qaryati.api.audit.savedview.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.time.Instant;
import java.util.UUID;

/** A named set of audit-log filters owned by one Revisor. */
@Entity
@Table(name = "audit_log_saved_views")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditLogSavedView extends BaseEntity
{
    @Column(name = "owner_revisor_id", nullable = false, updatable = false)
    private UUID ownerRevisorId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 60)
    private String action;

    @Column(name = "village_id")
    private UUID villageId;

    @Column(name = "from_timestamp")
    private Instant from;

    @Column(name = "to_timestamp")
    private Instant to;

    /** Creates a saved view for the authenticated Revisor. */
    public AuditLogSavedView(UUID ownerRevisorId, String name, String action, UUID villageId,
                             Instant from, Instant to)
    {
        this.ownerRevisorId = ownerRevisorId;
        update(name, action, villageId, from, to);
    }

    /** Replaces the name and filters without changing ownership or identity. */
    public void update(String name, String action, UUID villageId, Instant from, Instant to)
    {
        this.name = name;
        this.action = action;
        this.villageId = villageId;
        this.from = from;
        this.to = to;
    }
}
