package ps.qaryati.api.editorial.contentrequest.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import ps.qaryati.api.shared.domain.BaseEntity;
import java.time.Instant;
import java.util.UUID;

/** One proposed edit in a draft and its application state. */
@Getter
@Entity
@Table(name = "content_changes")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContentChange extends BaseEntity
{
    @Column(name = "request_id", nullable = false)
    private UUID requestId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ChangeOperation operation;
    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 40)
    private TargetType targetType;
    @Column(name = "target_record_id")
    private UUID targetRecordId;
    @Column(name = "field_name", length = 60)
    private String fieldName;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "old_value", columnDefinition = "jsonb")
    private String oldValue;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_value", columnDefinition = "jsonb")
    private String newValue;
    @Column(name = "change_reason", columnDefinition = "text")
    private String changeReason;
    @Column(name = "conflict_key", nullable = false, length = 500)
    private String conflictKey;
    @Column(name = "applied_at")
    private Instant appliedAt;

    /**
     * Records when this reviewed change became effective.
     *
     * @param when the approval time shared by the request and its cycle
     */
    public void markApplied(Instant when)
    {
        appliedAt = when;
    }

    /**
     * Values and rationale used to revise a proposed content change.
     *
     * @param oldValue the old value supplied to this operation
     * @param newValue the new value supplied to this operation
     * @param changeReason the change reason supplied to this operation
     */
    public record Values(String oldValue, String newValue, String changeReason) {}

    /**
     * Creates a content change with its required collaborators or values.
     *
     * @param requestId the content request ID
     * @param operation the operation supplied to this operation
     * @param targetType the target type supplied to this operation
     * @param targetRecordId the target record ID ID
     * @param fieldName the field name supplied to this operation
     * @param values the values supplied to this operation
     */
    public ContentChange(UUID requestId, ChangeOperation operation, TargetType targetType,
                         UUID targetRecordId, String fieldName, Values values)
    {
        this.requestId = requestId;
        this.operation = operation;
        this.targetType = targetType;
        this.targetRecordId = targetRecordId;
        this.fieldName = fieldName;
        this.oldValue = values.oldValue();
        this.newValue = values.newValue();
        this.changeReason = values.changeReason();
        this.conflictKey = targetType + ":" + targetRecordId + ":" + (fieldName == null ? "ADD" : fieldName);
    }

    /**
     * Replaces the stored proposal values with the validated revision.
     *
     * @param newValue the new value supplied to this operation
     * @param changeReason the change reason supplied to this operation
     */
    public void revise(String newValue, String changeReason)
    {
        this.newValue = newValue;
        this.changeReason = changeReason;
    }
}
