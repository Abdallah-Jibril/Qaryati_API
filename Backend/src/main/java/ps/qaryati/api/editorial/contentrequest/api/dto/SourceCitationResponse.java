package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.UUID;
public record SourceCitationResponse(UUID citationId, UUID sourceId, String referenceNote,
        String pageNumber, String sectionName) {}
