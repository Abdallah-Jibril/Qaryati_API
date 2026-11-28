package ps.qaryati.api.reference.citationassessment.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.reference.citationassessment.api.dto.*;
import ps.qaryati.api.reference.citationassessment.infrastructure.CitationAssessmentRow;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class CitationAssessmentMapper
{
    private final ObjectMapper objectMapper;

    public CitationAssessmentSummaryResponse toSummary(CitationAssessmentRow row)
    {
        return new CitationAssessmentSummaryResponse(
                row.citationId(), row.requestId(), row.villageId(), row.contentChangeId(),
                new SourceSummaryResponse(row.sourceId(), row.sourceType(), row.sourceTitle(), row.authorityType(),
                        row.author(), row.publisher(), row.publicationYear()),
                row.pageNumber(), row.sectionName(), row.referenceNote(), row.evidenceStatus(),
                row.citationCreatedAt());
    }

    public CitationAssessmentDetailResponse toDetail(CitationAssessmentRow row)
    {
        SourceDetailResponse source = new SourceDetailResponse(
                row.sourceId(), row.sourceType(), row.sourceTitle(), row.authorityType(), row.author(),
                row.publisher(), row.publicationYear(), row.url(), row.sourceNotes(),
                row.sourceCreatedAt(), row.sourceUpdatedAt());
        return new CitationAssessmentDetailResponse(
                row.citationId(), row.requestId(), row.villageId(), row.requestStatus(), row.contentChangeId(),
                row.operation(), row.targetType(), row.targetRecordId(), row.fieldName(), json(row.oldValue()),
                json(row.newValue()), source, row.pageNumber(), row.sectionName(), row.referenceNote(),
                row.evidenceStatus(), row.assessedBy(), row.assessmentNote(), row.assessedAt(),
                row.citationCreatedAt(), row.citationUpdatedAt());
    }

    private JsonNode json(String value)
    {
        return value == null ? null : objectMapper.readTree(value);
    }
}
