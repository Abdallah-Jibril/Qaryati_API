package ps.qaryati.api.revisor.reviewrequest.domain.snapshot;

import java.util.UUID;

/**
 * Frozen citation and source details stored with the submitted review.
 *
 * @param citationId the source citation ID
 * @param contentChangeId the content change ID ID
 * @param sourceId the catalog source ID
 * @param sourceType the source type supplied to this operation
 * @param title the title supplied to this operation
 * @param authorityType the authority type supplied to this operation
 * @param author the author supplied to this operation
 * @param publisher the publisher supplied to this operation
 * @param publicationYear the publication year supplied to this operation
 * @param url the URL supplied to this operation
 * @param sourceNotes the source notes supplied to this operation
 * @param pageNumber the page number supplied to this operation
 * @param sectionName the section name supplied to this operation
 * @param referenceNote the reference note supplied to this operation
 */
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
        String pageNumber,
        String sectionName,
        String referenceNote
) {}
