package ps.qaryati.api.reference.citationassessment.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.reference.citationassessment.api.dto.*;
import ps.qaryati.api.reference.citationassessment.infrastructure.CitationAssessmentRow;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Maps citation assessment records into the response model. */
@Component
@RequiredArgsConstructor
public class CitationAssessmentMapper
{
    private final ObjectMapper objectMapper;

    /**
     * Maps the supplied citation assessment data to summary form.
     *
     * @param row the database row to read
     * @return the resulting citation assessment summary response
     */
    public CitationAssessmentSummaryResponse toSummary(CitationAssessmentRow row)
    {
        return new CitationAssessmentSummaryResponse(
                row.citationId(), row.requestId(), row.villageId(), row.contentChangeId(),
                new SourceSummaryResponse(row.sourceId(), row.sourceType(), row.sourceTitle(), row.authorityType(),
                        row.author(), row.publisher(), row.publicationYear()),
                row.pageNumber(), row.sectionName(), row.referenceNote(), row.evidenceStatus(),
                row.citationCreatedAt());
    }

    /**
     * Maps the supplied citation assessment data to detail form.
     *
     * @param row the database row to read
     * @return the resulting citation assessment detail response
     */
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

    /**
     * Parses a stored proposed value into JSON for the response.
     *
     * @param value the value to convert or validate
     * @return the resulting JSON node
     */
    private JsonNode json(String value)
    {
        return value == null ? null : objectMapper.readTree(value);
    }
}
