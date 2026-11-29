package ps.qaryati.api.reference.citationassessment.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.AssertTrue;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;

/**
 * Validated input for assess citation.
 *
 * @param evidenceStatus the state of the citation evidence
 * @param assessmentNote the assessment note supplied to this operation
 */
public record AssessCitationRequest(
        @NotNull EvidenceStatus evidenceStatus,
        String assessmentNote)
{
    /**
     * Checks whether decision valid applies to the assess citation.
     *
     * @return whether the stated condition holds
     */
    @AssertTrue(message = "Only ACCEPTED or REJECTED may be submitted.")
    public boolean isDecisionValid()
    {
        return evidenceStatus == null || evidenceStatus != EvidenceStatus.PENDING;
    }

    /**
     * Checks whether rejection note valid applies to the assess citation.
     *
     * @return whether the stated condition holds
     */
    @AssertTrue(message = "A meaningful assessment note is required when evidence is rejected.")
    public boolean isRejectionNoteValid()
    {
        return evidenceStatus != EvidenceStatus.REJECTED
                || (assessmentNote != null && !assessmentNote.isBlank());
    }
}
