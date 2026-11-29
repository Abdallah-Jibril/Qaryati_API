package ps.qaryati.api.editorial.contentrequest.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.domain.*;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AssignedNewVillageHypermediaAssemblerTest
{
    private final UUID request = UUID.randomUUID(), village = UUID.randomUUID();
    private final JsonMapper json = JsonMapper.builder().build();
    private final AssignedNewVillageHypermediaAssembler links = new AssignedNewVillageHypermediaAssembler(json);

    @BeforeEach void context()
    {
        var servlet = new MockHttpServletRequest();
        servlet.setContextPath("/qaryati");
        servlet.setRequestURI("/qaryati/api/v1/editor/new-village-assignments");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(servlet));
    }

    @AfterEach void clear() { RequestContextHolder.resetRequestAttributes(); }

    private VillageDraftResponse draft(List<ContentChangeResponse> changes)
    { return new VillageDraftResponse(request, village, "DRAFT", 3, changes, Instant.now(), Instant.now()); }

    @Test void submitAppearsOnlyForProposalWithSourceAndLinksStayPrivate()
    {
        var empty = links.draft(draft(List.of()));
        assertFalse(empty.path("_links").has("submit"));
        assertEquals("/qaryati/api/v1/editor/new-village-assignments/" + request,
                empty.path("_links").path("update").path("href").asText());
        assertFalse(empty.path("_links").has("village"));

        var unsourced = new ContentChangeResponse(UUID.randomUUID(), ChangeOperation.UPDATE,
                TargetType.VILLAGE, village, "historicalOverview", json.readTree("null"),
                json.readTree("\"History\""), null, List.of());
        assertFalse(links.draft(draft(List.of(unsourced))).path("_links").has("submit"));

        var sourced = new ContentChangeResponse(unsourced.changeId(), ChangeOperation.UPDATE,
                TargetType.VILLAGE, village, "historicalOverview", json.readTree("null"),
                json.readTree("\"History\""), null,
                List.of(new SourceCitationResponse(UUID.randomUUID(), UUID.randomUUID(), null, null, null)));
        assertFalse(links.draft(draft(List.of(unsourced, sourced))).path("_links").has("submit"));
        var result = links.draft(draft(List.of(sourced)));
        assertEquals("POST", result.path("_links").path("submit").path("method").asText());
        assertEquals("/qaryati/api/v1/editor/revisors",
                result.path("_links").path("revisors").path("href").asText());
        assertEquals("/qaryati/api/v1/editor/new-village-assignments/" + request + "/submit",
                result.path("_links").path("submit").path("href").asText());
    }

    @Test void pagePreservesFilterAndBoundsNavigation()
    {
        var item = new VillageDraftSummaryResponse(request, village, "DRAFT", 3, Instant.now(), Instant.now());
        var middle = links.page(new VillageDraftPageResponse(List.of(item), 1, 2, 5, 3),
                new VillageDraftSearchRequest(village, 1, 2));
        assertTrue(middle.path("_links").has("prev"));
        assertTrue(middle.path("_links").has("next"));
        assertTrue(middle.path("_links").path("next").path("href").asText().contains("villageId=" + village));
        assertEquals("GET", middle.path("content").get(0).path("_links").path("self").path("method").asText());

        var first = links.page(new VillageDraftPageResponse(List.of(), 0, 20, 0, 0),
                new VillageDraftSearchRequest(null, 0, 20));
        assertFalse(first.path("_links").has("prev"));
        assertFalse(first.path("_links").has("next"));
        assertFalse(first.path("_links").path("self").path("href").asText().contains("villageId"));

        var last = links.page(new VillageDraftPageResponse(List.of(), 10000, 1, 10002, 10002),
                new VillageDraftSearchRequest(null, 10000, 1));
        assertFalse(last.path("_links").has("next"));
    }
}
