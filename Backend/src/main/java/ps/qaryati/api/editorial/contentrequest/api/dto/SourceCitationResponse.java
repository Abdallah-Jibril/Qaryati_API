package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.UUID;
/**
 * API representation of source citation.
 *
 * @param citationId the source citation ID
 * @param sourceId the catalog source ID
 * @param referenceNote the reference note supplied to this operation
 * @param pageNumber the page number supplied to this operation
 * @param sectionName the section name supplied to this operation
 */
public record SourceCitationResponse(UUID citationId, UUID sourceId, String referenceNote,
        String pageNumber, String sectionName) {}
