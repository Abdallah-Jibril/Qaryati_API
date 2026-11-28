package ps.qaryati.api.reference.citationassessment.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;

public record CitationAssessmentSearchRequest(
        EvidenceStatus status,
        @Min(0) @Max(10000) Integer page,
        @Min(1) @Max(100) Integer size)
{
    public CitationAssessmentSearchRequest
    {
        status = status == null ? EvidenceStatus.PENDING : status;
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}
