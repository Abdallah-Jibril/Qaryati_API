package ps.qaryati.api.reference.source.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.reference.source.api.SourceController;
import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.SourceType;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.ApiNavigation;

import java.util.Map;
import java.util.UUID;

/**
 * API representation of source summary.
 *
 * @param id the identifier of the requested record
 * @param type the type supplied to this operation
 * @param title the title supplied to this operation
 * @param authorityType the authority type supplied to this operation
 * @param author the author supplied to this operation
 * @param publisher the publisher supplied to this operation
 * @param publicationYear the publication year supplied to this operation
 */
public record SourceSummaryResponse(
        UUID id,
        SourceType type,
        String title,
        AuthorityType authorityType,
        String author,
        String publisher,
        Integer publicationYear
)
{
    /**
     * Builds navigation links for the source summary response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of("self", ApiNavigation.item(SourceController.class, id));
    }
}
