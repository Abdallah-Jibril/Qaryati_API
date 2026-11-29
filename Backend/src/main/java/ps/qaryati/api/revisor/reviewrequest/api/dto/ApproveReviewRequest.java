package ps.qaryati.api.revisor.reviewrequest.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Approval of a specific snapshot, with an optional reason for the audit trail.
 *
 * @param reviewCycleId the cycle ID returned with the review details
 * @param reviewComment optional context for the approval
 */
public record ApproveReviewRequest(@NotNull UUID reviewCycleId, @Size(max = 500) String reviewComment)
{
    /**
     * Normalizes surrounding whitespace on the optional comment.
     *
     * @param reviewCycleId the reviewed cycle
     * @param reviewComment the optional comment
     */
    public ApproveReviewRequest
    {
        if (reviewComment != null)
        {
            reviewComment = reviewComment.strip();
        }
    }
}
