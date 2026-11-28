package ps.qaryati.api.reference.citationassessment.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.AssertTrue;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;

public record AssessCitationRequest(
        @NotNull EvidenceStatus evidenceStatus,
        String assessmentNote)
{
    @AssertTrue(message = "Only ACCEPTED or REJECTED may be submitted.")
    public boolean isDecisionValid()
    {
        return evidenceStatus == null || evidenceStatus != EvidenceStatus.PENDING;
    }

    @AssertTrue(message = "A meaningful assessment note is required when evidence is rejected.")
    public boolean isRejectionNoteValid()
    {
        return evidenceStatus != EvidenceStatus.REJECTED
                || (assessmentNote != null && !assessmentNote.isBlank());
    }
}
