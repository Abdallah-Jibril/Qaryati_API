package ps.qaryati.api.revisor.reviewrequest.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.revisor.reviewrequest.api.RevisorNewVillageDraftController;
import ps.qaryati.api.revisor.reviewrequest.api.RevisorReviewQueueController;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.ApiNavigation;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Summary of a content request waiting on its assigned revisor.
 *
 * @param requestId the content request ID
 * @param reviewCycleId the review cycle ID ID
 * @param cycleNumber the cycle number supplied to this operation
 * @param villageId the village ID
 * @param villageArabicName the village arabic name supplied to this operation
 * @param villageEnglishName the village english name supplied to this operation
 * @param requestType the request type supplied to this operation
 * @param title the title supplied to this operation
 * @param submittedAt the submitted at supplied to this operation
 */
public record ReviewQueueItemResponse(
        UUID requestId,
        UUID reviewCycleId,
        int cycleNumber,
        UUID villageId,
        String villageArabicName,
        String villageEnglishName,
        String requestType,
        String title,
        Instant submittedAt
)
{
    /**
     * Builds navigation links for the review queue item response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        var self = ApiNavigation.item(RevisorReviewQueueController.class, requestId);
        if ("NEW_VILLAGE".equals(requestType))
            return Map.of("self", self,
                    "newVillageDraft", ApiNavigation.item(RevisorNewVillageDraftController.class, villageId));
        return Map.of("self", self);
    }
}
