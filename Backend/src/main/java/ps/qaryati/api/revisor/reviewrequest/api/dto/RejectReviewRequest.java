package ps.qaryati.api.revisor.reviewrequest.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Identifies the exact review cycle to reject and explains what needs correction.
 *
 * @param reviewCycleId the cycle ID returned in the review details
 * @param reviewComment the required explanation, up to 500 characters
 */
public record RejectReviewRequest(
        @NotNull UUID reviewCycleId,
        @NotBlank @Size(max = 500) String reviewComment)
{
    /**
     * Trims surrounding whitespace before validating and storing the reason.
     *
     * @param reviewCycleId the cycle to reject
     * @param reviewComment the reason supplied by the revisor
     */
    public RejectReviewRequest
    {
        if (reviewComment != null) reviewComment = reviewComment.strip();
    }
}
