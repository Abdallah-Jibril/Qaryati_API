package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.*;
import tools.jackson.databind.JsonNode;
import ps.qaryati.api.editorial.contentrequest.domain.*;
/**
 * API representation of content change.
 *
 * @param changeId the proposed change ID
 * @param operation the operation supplied to this operation
 * @param targetType the target type supplied to this operation
 * @param targetId the target ID ID
 * @param fieldName the field name supplied to this operation
 * @param oldValue the old value supplied to this operation
 * @param newValue the new value supplied to this operation
 * @param changeReason the change reason supplied to this operation
 * @param citations the citations included in this operation
 */
public record ContentChangeResponse(UUID changeId, ChangeOperation operation, TargetType targetType,
        UUID targetId, String fieldName, JsonNode oldValue, JsonNode newValue, String changeReason,
        List<SourceCitationResponse> citations) {}
