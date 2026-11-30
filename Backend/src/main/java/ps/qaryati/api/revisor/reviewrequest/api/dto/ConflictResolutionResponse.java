package ps.qaryati.api.revisor.reviewrequest.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.revisor.reviewrequest.domain.ConflictResolutionType;
import ps.qaryati.api.revisor.reviewrequest.domain.ConflictStatus;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Confirmation of the conflict resolution recorded for an active review. */
public record ConflictResolutionResponse(
        UUID requestId,
        UUID reviewCycleId,
        UUID conflictId,
        ConflictStatus status,
        ConflictResolutionType resolutionType,
        String resolutionReason,
        UUID resolvedBy,
        Instant resolvedAt,
        @JsonProperty("_links") Map<String, ApiLink> links) {}
