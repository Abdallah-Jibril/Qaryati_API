package ps.qaryati.api.revisor.reviewrequest.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.HttpMethod;
import ps.qaryati.api.revisor.reviewrequest.api.RevisorReviewQueueController;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.SourceSnapshot;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.ApiNavigation;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Current assigned review with verified content and source snapshots.
 *
 * @param requestId the content request ID
 * @param reviewCycleId the review cycle ID ID
 * @param cycleNumber the cycle number supplied to this operation
 * @param requestStatus the request status supplied to this operation
 * @param reviewCycleStatus the review cycle status supplied to this operation
 * @param requestType the request type supplied to this operation
 * @param title the title supplied to this operation
 * @param village the village supplied to this operation
 * @param submittedAt the submitted at supplied to this operation
 * @param snapshotHash the snapshot hash supplied to this operation
 * @param contentSnapshot the content snapshot supplied to this operation
 * @param sourceSnapshot the source snapshot supplied to this operation
 */
public record ReviewRequestDetailResponse(
        UUID requestId,
        UUID reviewCycleId,
        int cycleNumber,
        String requestStatus,
        String reviewCycleStatus,
        String requestType,
        String title,
        VillageSummary village,
        Instant submittedAt,
        String snapshotHash,
        ContentSnapshot contentSnapshot,
        SourceSnapshot sourceSnapshot
)
{
    /**
     * Builds navigation links for the review request detail response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of("self", ApiNavigation.item(RevisorReviewQueueController.class, requestId),
                "queue", ApiNavigation.get(ApiNavigation.route(RevisorReviewQueueController.class)),
                "approve", new ApiLink(ApiNavigation.route(RevisorReviewQueueController.class)
                        .pathSegment(requestId.toString(), RevisorReviewQueueController.APPROVAL_SEGMENT)
                        .build().toUriString(), HttpMethod.PUT.name()));
    }

    /**
     * Village identity and names recorded for the review request.
     *
     * @param id the identifier of the requested record
     * @param arabicName the arabic name supplied to this operation
     * @param englishName the english name supplied to this operation
     */
    public record VillageSummary(UUID id, String arabicName, String englishName) {}
}
