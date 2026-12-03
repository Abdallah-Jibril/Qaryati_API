package ps.qaryati.api.revisor.reviewrequest.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * A recorded rejection of a review cycle.
 *
 * @param requestId the original content request
 * @param reviewCycleId the rejected review cycle
 * @param status the resulting request status
 * @param reviewedBy the revisor who rejected the cycle
 * @param reviewedAt the time of rejection
 * @param reviewComment the recorded explanation for the rejection
 * @param links navigation available to the revisor
 */
public record ReviewRejectionResponse(UUID requestId, UUID reviewCycleId, String status,
                                      UUID reviewedBy, Instant reviewedAt, String reviewComment,
                                      @JsonProperty("_links") Map<String, ApiLink> links) {}
