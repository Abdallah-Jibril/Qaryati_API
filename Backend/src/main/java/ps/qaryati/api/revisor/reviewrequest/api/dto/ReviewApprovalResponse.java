package ps.qaryati.api.revisor.reviewrequest.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Confirmation that the assigned revisor approved and applied a frozen review.
 *
 * @param requestId the approved request
 * @param reviewCycleId the completed review cycle
 * @param villageId the published village affected by the decision
 * @param status the resulting request status
 * @param reviewedBy the revisor who approved the request
 * @param reviewedAt the approval and application timestamp
 * @param appliedChanges the number of changes applied atomically
 * @param links navigation to the remaining reviews and the published village
 */
public record ReviewApprovalResponse(UUID requestId, UUID reviewCycleId, UUID villageId, String status,
                                     UUID reviewedBy, Instant reviewedAt, int appliedChanges,
                                     @JsonProperty("_links") Map<String, ApiLink> links) {}
