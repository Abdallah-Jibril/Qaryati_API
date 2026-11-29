package ps.qaryati.api.geography.village.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

final class VillageCatalogPage extends PageImpl<VillageSummaryResponse> {

    private final Map<String, ApiLink> links;

    VillageCatalogPage(Page<VillageSummaryResponse> page, Map<String, ApiLink> links) {
        super(page.getContent(), page.getPageable(), page.getTotalElements());
        this.links = Map.copyOf(links);
    }

    @JsonProperty("_links")
    public Map<String, ApiLink> links() {
        return links;
    }
}
