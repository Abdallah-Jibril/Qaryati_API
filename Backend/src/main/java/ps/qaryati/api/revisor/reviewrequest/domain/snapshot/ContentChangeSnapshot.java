package ps.qaryati.api.revisor.reviewrequest.domain.snapshot;

import tools.jackson.databind.JsonNode;

import java.util.UUID;

/**
 * Frozen representation of a content change submitted for review.
 *
 * @param changeId the proposed change ID
 * @param operation the operation supplied to this operation
 * @param targetType the target type supplied to this operation
 * @param targetRecordId the target record ID ID
 * @param fieldName the field name supplied to this operation
 * @param oldValue the old value supplied to this operation
 * @param newValue the new value supplied to this operation
 * @param changeReason the change reason supplied to this operation
 * @param conflictKey the conflict key supplied to this operation
 */
public record ContentChangeSnapshot(
        UUID changeId,
        String operation,
        String targetType,
        UUID targetRecordId,
        String fieldName,
        JsonNode oldValue,
        JsonNode newValue,
        String changeReason,
        String conflictKey
)
{
    /**
     * Creates a content change snapshot from the supplied values.
     *
     * @param changeId the proposed change ID
     * @param operation the operation supplied to this operation
     * @param targetType the target type supplied to this operation
     * @param targetRecordId the target record ID ID
     * @param fieldName the field name supplied to this operation
     * @param oldValue the old value supplied to this operation
     * @param newValue the new value supplied to this operation
     * @param changeReason the change reason supplied to this operation
     * @param conflictKey the conflict key supplied to this operation
     */
    public ContentChangeSnapshot
    {
        oldValue = oldValue == null ? null : oldValue.deepCopy();
        newValue = newValue == null ? null : newValue.deepCopy();
    }

    /**
     * Returns the old value for this content change snapshot.
     *
     * @return the resulting JSON node
     */
    @Override public JsonNode oldValue() { return oldValue == null ? null : oldValue.deepCopy(); }
    /**
     * Returns the new value for this content change snapshot.
     *
     * @return the resulting JSON node
     */
    @Override public JsonNode newValue() { return newValue == null ? null : newValue.deepCopy(); }
}
