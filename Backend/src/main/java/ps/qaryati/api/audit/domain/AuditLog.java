package ps.qaryati.api.audit.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

/** Independent of BaseEntity: audit_logs has no updated_at column. */
@Entity
@Table(name = "audit_logs")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditLog
{
    @Id
    private UUID id;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
    @Column(name = "actor_user_id")
    private UUID actorUserId;
    @Column(name = "actor_type", nullable = false, length = 30)
    private String actorType;
    @Column(name = "actor_role", length = 20)
    private String actorRole;
    @Column(name = "subject_user_id")
    private UUID subjectUserId;
    @Column(name = "village_id")
    private UUID villageId;
    @Column(name = "request_id")
    private UUID requestId;
    @Column(name = "suggestion_id")
    private UUID suggestionId;
    @Column(nullable = false, length = 60)
    private String action;
    @Column(nullable = false, length = 10)
    private String outcome;
    @Column(name = "entity_type", nullable = false, length = 40)
    private String entityType;
    @Column(name = "entity_id")
    private UUID entityId;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before_data", columnDefinition = "jsonb")
    private String beforeData;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after_data", columnDefinition = "jsonb")
    private String afterData;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String metadata;
    @Column(name = "correlation_id", nullable = false, length = 100)
    private String correlationId;

    /**
     * Creates an audit log with its required collaborators or values.
     *
     * @param context the caller, target, and tracing data for the operation
     * @param event the event supplied to this operation
     * @param before the state before the recorded action
     * @param after the state after the recorded action
     * @param metadata the metadata supplied to this operation
     */
    public AuditLog(AuditContext context, AuditEvent event, String before, String after, String metadata)
    {
        id = UUID.randomUUID();
        createdAt = occurredAt = Instant.now();
        actorUserId = context.actorUserId();
        boolean systemActor = actorUserId == null;
        actorType = systemActor ? "SYSTEM" : "STAFF_USER";
        actorRole = systemActor ? null : context.actorRole().name();
        subjectUserId = context.subjectUserId();
        villageId = context.village();
        requestId = context.request();
        this.action = event.action();
        outcome = event.outcome().name();
        this.entityType = event.entityType();
        this.entityId = event.entityId();
        suggestionId = "VISITOR_SUGGESTION".equals(entityType) ? entityId : null;
        beforeData = before;
        afterData = after;
        this.metadata = metadata;
        correlationId = context.correlation();
    }

    /**
     * Returns the action for the audit log.
     *
     * @return the action value
     */
    public String getAction()
    {
        return action;
    }

    /**
     * Returns the before data for the audit log.
     *
     * @return the before data value
     */
    public String getBeforeData()
    {
        return beforeData;
    }
}
