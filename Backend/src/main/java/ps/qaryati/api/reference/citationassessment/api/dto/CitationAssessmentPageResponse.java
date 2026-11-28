package ps.qaryati.api.reference.citationassessment.api.dto;

import java.util.List;

public record CitationAssessmentPageResponse(
        List<CitationAssessmentSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages)
{
}
