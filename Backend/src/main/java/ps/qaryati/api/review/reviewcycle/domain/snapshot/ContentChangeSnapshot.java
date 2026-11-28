package ps.qaryati.api.review.reviewcycle.domain.snapshot;

import tools.jackson.databind.JsonNode;

import java.util.UUID;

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
    public ContentChangeSnapshot
    {
        oldValue = oldValue == null ? null : oldValue.deepCopy();
        newValue = newValue == null ? null : newValue.deepCopy();
    }

    @Override public JsonNode oldValue() { return oldValue == null ? null : oldValue.deepCopy(); }
    @Override public JsonNode newValue() { return newValue == null ? null : newValue.deepCopy(); }
}
