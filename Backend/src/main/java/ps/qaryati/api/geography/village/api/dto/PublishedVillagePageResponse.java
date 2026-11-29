package ps.qaryati.api.geography.village.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import ps.qaryati.api.shared.web.ApiLink;

import java.io.Serial;
import java.util.Map;

/** Adds navigation to the published catalog's existing page representation. */
public final class PublishedVillagePageResponse extends PageImpl<VillageSummaryResponse>
{
    @Serial private static final long serialVersionUID = 1L;
    private final transient Map<String, ApiLink> links;

    /**
     * Creates a published village page response from the supplied values.
     *
     * @param page the zero-based page index
     * @param links the links supplied to this operation
     */
    public PublishedVillagePageResponse(Page<VillageSummaryResponse> page, Map<String, ApiLink> links)
    {
        super(page.getContent(), page.getPageable(), page.getTotalElements());
        this.links = Map.copyOf(links);
    }

    /**
     * Builds navigation links for the published village page response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return links;
    }
}
