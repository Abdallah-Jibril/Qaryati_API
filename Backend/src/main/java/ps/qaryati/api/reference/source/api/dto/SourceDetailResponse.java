package ps.qaryati.api.reference.source.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.reference.source.api.SourceController;
import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.SourceType;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.ApiNavigation;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * API representation of source detail.
 *
 * @param id the identifier of the requested record
 * @param type the type supplied to this operation
 * @param title the title supplied to this operation
 * @param authorityType the authority type supplied to this operation
 * @param author the author supplied to this operation
 * @param publisher the publisher supplied to this operation
 * @param publicationYear the publication year supplied to this operation
 * @param url the URL supplied to this operation
 * @param notes the notes supplied to this operation
 * @param createdAt the created at supplied to this operation
 * @param updatedAt the updated at supplied to this operation
 */
public record SourceDetailResponse(
        UUID id,
        SourceType type,
        String title,
        AuthorityType authorityType,
        String author,
        String publisher,
        Integer publicationYear,
        String url,
        String notes,
        Instant createdAt,
        Instant updatedAt
)
{
    /**
     * Builds navigation links for the source detail response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of("self", ApiNavigation.item(SourceController.class, id),
                "sources", ApiNavigation.get(ApiNavigation.route(SourceController.class)));
    }
}
