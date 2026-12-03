package ps.qaryati.api.editor.villagedraft.api;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.*;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.domain.*;
import ps.qaryati.api.editor.villagedraft.application.DraftLinkPolicy;
import ps.qaryati.api.editor.villagedraft.application.ResubmissionLinkPolicy;
import ps.qaryati.api.editor.villagedraft.infrastructure.DraftLinkAvailabilityRepository;
import ps.qaryati.api.shared.web.ApiLink;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DraftHypermediaAssemblerTest
{
    private final UUID owner = UUID.randomUUID(), request = UUID.randomUUID(), village = UUID.randomUUID();
    private final UUID first = UUID.randomUUID(), second = UUID.randomUUID();
    private final JsonMapper json = JsonMapper.builder().build();
    private final DraftLinkAvailabilityRepository repository = mock(DraftLinkAvailabilityRepository.class);
    private final ResubmissionLinkPolicy resubmission = mock(ResubmissionLinkPolicy.class);
    private final DraftHypermediaAssembler assembler = new DraftHypermediaAssembler(json, new DraftLinkPolicy(repository), resubmission);

    @BeforeEach void setup()
    {
        var servlet = new MockHttpServletRequest();
        servlet.setContextPath("/qaryati");
        servlet.setRequestURI("/qaryati/api/v1/editor/drafts");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(servlet));
    }
    @AfterEach void cleanup() { RequestContextHolder.resetRequestAttributes(); }

    private DraftLinkAvailabilityRepository.Availability row(String status, long version, UUID applied)
    {
        var row = mock(DraftLinkAvailabilityRepository.Availability.class);
        when(row.getRequestId()).thenReturn(request);
        when(row.getVillageId()).thenReturn(village);
        when(row.getVillageStatus()).thenReturn(status);
        when(row.getVersion()).thenReturn(version);
        when(row.getAppliedChangeId()).thenReturn(applied);
        return row;
    }
    @Test void deleteIsAddedAlongsideEdt04LinksOnlyForEligibleMatchingVersion()
    {
        var eligible = row("PUBLISHED", 7, null);
        when(eligible.getDeletable()).thenReturn(true);
        available(eligible);
        var result = assembler.draft(owner, draft());
        assertEquals("/qaryati/api/v1/editor/drafts/" + request + "?expectedVersion=7",
                result.path("_links").path("delete").path("href").asText());
        assertEquals("DELETE", result.path("_links").path("delete").path("method").asText());
        assertTrue(result.path("_links").has("update"));
        assertTrue(result.path("changes").get(0).path("_links").has("removeChange"));
        available(row("PUBLISHED", 7, null));
        assertFalse(assembler.draft(owner, draft()).path("_links").has("delete"));
    }

    @Test void submitAppearsOnlyForEligibleCurrentDraft()
    {
        var eligible = row("PUBLISHED", 7, null);
        when(eligible.getSubmittable()).thenReturn(true);
        available(eligible);
        var links = assembler.draft(owner, draft()).path("_links");
        assertEquals("/qaryati/api/v1/editor/drafts/" + request + "/submit",
                links.path("submit").path("href").asText());
        assertEquals("POST", links.path("submit").path("method").asText());
        assertEquals("/qaryati/api/v1/editor/revisors", links.path("revisors").path("href").asText());
        var stale = row("PUBLISHED", 8, null);
        when(stale.getSubmittable()).thenReturn(true);
        available(stale);
        assertFalse(assembler.draft(owner, draft()).path("_links").has("submit"));
    }
    @Test void rejectedUpdateAdvertisesResubmitOnlyWhenPolicyAllowsIt()
    {
        var rejected = row("PUBLISHED", 7, null);
        when(rejected.getRequestStatus()).thenReturn("REJECTED");
        available(rejected);
        var response = new VillageDraftResponse(request, village, "REJECTED", 7,
                draft().changes(), Instant.now(), Instant.now());
        when(resubmission.eligible(owner, request, 7)).thenReturn(true);
        var links = assembler.draft(owner, response).path("_links");
        assertEquals("/qaryati/api/v1/editor/submissions/" + request + "/resubmit",
                links.path("resubmit").path("href").asText());
        assertEquals("POST", links.path("resubmit").path("method").asText());
        assertTrue(links.has("review"));
        assertTrue(links.has("update"));
        assertTrue(links.has("revisors"));
        when(resubmission.eligible(owner, request, 7)).thenReturn(false);
        assertFalse(assembler.draft(owner, response).path("_links").has("resubmit"));
    }
    private VillageDraftResponse draft()
    {
        return new VillageDraftResponse(request, village, "DRAFT", 7,
                List.of(change(first), change(second)), Instant.now(), Instant.now());
    }
    private ContentChangeResponse change(UUID id)
    {
        return new ContentChangeResponse(id, ChangeOperation.UPDATE, TargetType.VILLAGE, village,
                "historicalOverview", json.readTree("null"), json.readTree("\"Proposal\""), "Reason",
                List.of(new SourceCitationResponse(UUID.randomUUID(), UUID.randomUUID(), null, "12", null)));
    }
    private void available(DraftLinkAvailabilityRepository.Availability... rows)
    {
        when(repository.findAvailable(owner, List.of(request))).thenReturn(List.of(rows));
    }

    @Test void preservesEveryOriginalFieldAndLeavesDtoAndAuditSerializationUntouched()
    {
        var draft = draft();
        var original = json.valueToTree(draft);
        available(row("PUBLISHED", 7, null));
        var result = assembler.draft(owner, draft);
        assertEquals(json.valueToTree(new ApiLink("/qaryati/api/v1/editor/drafts/" + request, "GET")),
                result.path("_links").path("self"));
        assertEquals(json.valueToTree(new ApiLink("/qaryati/api/v1/editor/drafts/" + request
                        + "/changes/" + first + "?expectedVersion=7", "DELETE")),
                result.path("changes").get(0).path("_links").path("removeChange"));
        assertEquals("/qaryati/api/v1/editor/drafts/" + request,
                result.path("_links").path("self").path("href").asText());
        assertEquals("/qaryati/api/v1/editor/villages/" + village,
                result.path("_links").path("update").path("href").asText());
        assertEquals("/qaryati/api/v1/editor/drafts/" + request + "/changes/" + first + "?expectedVersion=7",
                result.path("changes").get(0).path("_links").path("removeChange").path("href").asText());
        result.remove("_links");
        result.withArray("changes").forEach(node -> ((tools.jackson.databind.node.ObjectNode) node).remove("_links"));
        assertEquals(original, result);
        assertEquals(original, json.valueToTree(draft));
    }

    @ParameterizedTest @ValueSource(strings = {"ARCHIVED", "DRAFT", ""})
    void unpublishedVillageHasOnlyPrivateReadLinks(String status)
    {
        available(row(status, 7, null));
        var result = assembler.draft(owner, draft());
        assertEquals(2, result.path("_links").size());
        assertTrue(result.path("_links").has("self"));
        assertTrue(result.path("_links").has("drafts"));
        result.withArray("changes").forEach(node -> assertTrue(node.path("_links").isEmpty()));
    }

    @Test void appliedChangeCannotBeRemovedAndPreventsSaveButOtherChangeCanBeRemoved()
    {
        available(row("PUBLISHED", 7, first));
        var result = assembler.draft(owner, draft());
        assertFalse(result.path("_links").has("update"));
        assertTrue(result.path("changes").get(0).path("_links").isEmpty());
        assertTrue(result.path("changes").get(1).path("_links").has("removeChange"));
    }

    @Test void newerDatabaseVersionSuppressesStaleMutationLinks()
    {
        available(row("PUBLISHED", 8, null));
        var result = assembler.draft(owner, draft());
        assertFalse(result.path("_links").has("update"));
        assertTrue(result.path("_links").has("self"));
        result.withArray("changes").forEach(node -> assertTrue(node.path("_links").isEmpty()));
    }

    @Test void differentVillageSnapshotCannotAdvertiseVillageOrMutationActions()
    {
        var snapshot = row("PUBLISHED", 7, null);
        when(snapshot.getVillageId()).thenReturn(UUID.randomUUID());
        available(snapshot);
        var result = assembler.draft(owner, draft());
        assertEquals(Set.of("self", "drafts"), result.path("_links").propertyNames());
        result.withArray("changes").forEach(node -> assertTrue(node.path("_links").isEmpty()));
    }

    @Test void multipleSummariesShareOneEligibilityQuery()
    {
        UUID anotherRequest = UUID.randomUUID();
        var another = row("ARCHIVED", 3, null);
        when(another.getRequestId()).thenReturn(anotherRequest);
        var published = row("PUBLISHED", 7, null);
        when(published.getDeletable()).thenReturn(true);
        when(repository.findAvailable(owner, List.of(request, anotherRequest)))
                .thenReturn(List.of(published, another));
        var page = new VillageDraftPageResponse(List.of(
                new VillageDraftSummaryResponse(request, village, "DRAFT", 7, Instant.now(), Instant.now()),
                new VillageDraftSummaryResponse(anotherRequest, village, "DRAFT", 3, Instant.now(), Instant.now())),
                0, 20, 2, 1);
        var result = assembler.page(owner, page, new VillageDraftSearchRequest(null, 0, 20));
        assertTrue(result.path("content").get(0).path("_links").has("update"));
        assertEquals("/qaryati/api/v1/editor/drafts/" + request + "?expectedVersion=7",
                result.path("content").get(0).path("_links").path("delete").path("href").asText());
        assertFalse(result.path("content").get(1).path("_links").has("update"));
        assertFalse(result.path("content").get(1).path("_links").has("delete"));
        assertEquals("/qaryati/api/v1/editor/drafts/" + anotherRequest,
                result.path("content").get(1).path("_links").path("self").path("href").asText());
        verify(repository).findAvailable(owner, List.of(request, anotherRequest));
        verifyNoMoreInteractions(repository);
    }

    @Test void missingOwnershipOrDraftEligibilityHasNoResourceLinks()
    {
        available();
        var result = assembler.draft(owner, draft());
        assertTrue(result.path("_links").isEmpty());
        result.withArray("changes").forEach(node -> assertTrue(node.path("_links").isEmpty()));
        verify(repository).findAvailable(owner, List.of(request));
    }

    @Test void collectionRetainsEnvelopeFilterAndPaginationAndUsesOneEligibilityQuery()
    {
        available(row("PUBLISHED", 7, null));
        var summary = new VillageDraftSummaryResponse(request, village, "DRAFT", 7, Instant.now(), Instant.now());
        var page = new VillageDraftPageResponse(List.of(summary), 1, 2, 6, 3);
        var result = assembler.page(owner, page, new VillageDraftSearchRequest(village, 1, 2));
        assertEquals(6, result.path("totalElements").asInt());
        assertEquals(3, result.path("totalPages").asInt());
        assertTrue(result.path("content").get(0).path("_links").has("self"));
        for (String relation : List.of("self", "prev", "next"))
            assertTrue(result.path("_links").path(relation).path("href").asText().endsWith("&villageId=" + village));
        assertTrue(result.path("_links").path("prev").path("href").asText().contains("page=0&size=2"));
        assertTrue(result.path("_links").path("next").path("href").asText().contains("page=2&size=2"));
        verify(repository, times(1)).findAvailable(owner, List.of(request));
    }

    @Test void emptyFirstPageHasNoNavigationOrDatabaseQuery()
    {
        var result = assembler.page(owner, new VillageDraftPageResponse(List.of(), 0, 20, 0, 0),
                new VillageDraftSearchRequest(null, null, null));
        assertEquals(1, result.path("_links").size());
        assertEquals("/qaryati/api/v1/editor/drafts?page=0&size=20",
                result.path("_links").path("self").path("href").asText());
        verifyNoInteractions(repository);
    }

    @Test void rootContextKeepsRelativeLinksAndQueryParameters()
    {
        var servlet = new MockHttpServletRequest();
        servlet.setContextPath("");
        servlet.setRequestURI("/api/v1/editor/drafts");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(servlet));
        available(row("PUBLISHED", 7, null));
        var result = assembler.draft(owner, draft());
        assertEquals("/api/v1/editor/drafts/" + request,
                result.path("_links").path("self").path("href").asText());
        assertEquals("/api/v1/editor/drafts/" + request + "/changes/" + first + "?expectedVersion=7",
                result.path("changes").get(0).path("_links").path("removeChange").path("href").asText());
    }

    @Test void lastPageHasNoNextAndNeverAdvertisesPageBeyondValidationLimit()
    {
        var result = assembler.page(owner, new VillageDraftPageResponse(List.of(), 10000, 1, 10002, 10002),
                new VillageDraftSearchRequest(null, 10000, 1));
        assertFalse(result.path("_links").has("next"));
        assertTrue(result.path("_links").has("prev"));
    }
}
