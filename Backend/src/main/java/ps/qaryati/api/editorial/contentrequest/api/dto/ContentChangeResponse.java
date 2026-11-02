package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.*;
import tools.jackson.databind.JsonNode;
import ps.qaryati.api.editorial.contentrequest.domain.*;
public record ContentChangeResponse(UUID changeId, ChangeOperation operation, TargetType targetType,
        UUID targetId, String fieldName, JsonNode oldValue, JsonNode newValue, String changeReason,
        List<SourceCitationResponse> citations) {}
