package ps.qaryati.api.geography.village.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.List;
import java.util.Map;

public record VillageCatalogPage(
        List<VillageSummaryResponse> content,
        Pageable pageable,
        long totalElements,
        int totalPages,
        boolean last,
        int size,
        int number,
        Sort sort,
        int numberOfElements,
        boolean first,
        boolean empty,
        @JsonProperty("_links") Map<String, ApiLink> links
) {

    VillageCatalogPage(Page<VillageSummaryResponse> page, Map<String, ApiLink> links) {
        this(page.getContent(), page.getPageable(), page.getTotalElements(), page.getTotalPages(),
                page.isLast(), page.getSize(), page.getNumber(), page.getSort(), page.getNumberOfElements(),
                page.isFirst(), page.isEmpty(), Map.copyOf(links));
    }
}
