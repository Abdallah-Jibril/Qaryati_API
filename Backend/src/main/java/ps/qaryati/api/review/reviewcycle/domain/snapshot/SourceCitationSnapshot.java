package ps.qaryati.api.review.reviewcycle.domain.snapshot;

import java.util.UUID;

public record SourceCitationSnapshot(
        UUID citationId,
        UUID contentChangeId,
        UUID sourceId,
        String sourceType,
        String title,
        String authorityType,
        String author,
        String publisher,
        Integer publicationYear,
        String url,
        String sourceNotes,
        Integer pageFrom,
        Integer pageTo,
        String sectionLabel,
        String referenceNote
) {}
