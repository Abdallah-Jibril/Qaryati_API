package ps.qaryati.api.editorial.contentrequest.application;

import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.domain.*;
import ps.qaryati.api.editorial.contentrequest.infrastructure.*;
import ps.qaryati.api.reference.source.domain.*;
import ps.qaryati.api.reference.source.infrastructure.*;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class VillageDraftServiceTest
{
    private final UUID owner = UUID.randomUUID(), village = UUID.randomUUID(), request = UUID.randomUUID();
    private final JsonMapper json = JsonMapper.builder().build();
    private final VillageContentRequestRepository requests = mock(VillageContentRequestRepository.class);
    private final ContentChangeRepository changes = mock(ContentChangeRepository.class);
    private final SourceCitationRepository citations = mock(SourceCitationRepository.class);
    private final SourceRepository sources = mock(SourceRepository.class);
    private final VillageTargetReader targets = mock(VillageTargetReader.class);
    private final AuditLogWriter audit = mock(AuditLogWriter.class);
    private final VillageContentRequest root = new VillageContentRequest(village, owner);
    private final List<ContentChange> rows = new ArrayList<>();
    private VillageDraftService service;

    @BeforeEach void setup()
    {
        ReflectionTestUtils.setField(root, "id", request);
        var validator = new ContentChangeValidator();
        service = new VillageDraftService(requests, changes, citations, sources, targets, validator,
                Validation.buildDefaultValidatorFactory().getValidator(), new VillageDraftMapper(json), json, audit);
        when(requests.findByIdAndAssignedEditorId(request, owner)).thenReturn(Optional.of(root));
        when(requests.saveAndFlush(any())).thenReturn(root);
        when(requests.claimVersion(request, owner, 0)).thenAnswer(call ->
        { ReflectionTestUtils.setField(root, "version", 1L); return 1; });
        when(changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(request)).thenReturn(rows);
        when(changes.save(any())).thenAnswer(call ->
        {
            ContentChange c = call.getArgument(0);
            ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
            return c;
        });
        when(citations.save(any())).thenAnswer(call ->
        {
            SourceCitation c = call.getArgument(0);
            ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
            return c;
        });
        when(targets.read(TargetType.VILLAGE, village, village)).thenReturn(
                json.createObjectNode().put("historicalOverview", "Published").put("englishName", "Village"));
    }
    private SaveVillageDraftRequest payload(String changesJson, boolean create)
    {
        return json.readValue("{\"changes\":" + changesJson + (create ? "" :
                ",\"requestId\":\"" + request + "\",\"expectedVersion\":0") + "}", SaveVillageDraftRequest.class);
    }
    private String update(String value)
    {
        return "{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village +
                "\",\"fieldName\":\"historicalOverview\",\"newValue\":" + value + "}";
    }
    private ContentChange existing()
    {
        ContentChange c = new ContentChange(request, ChangeOperation.UPDATE, TargetType.VILLAGE, village,
                "historicalOverview", "\"Published\"", "\"First\"", null);
        ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
        rows.add(c);
        return c;
    }

    @Test void createsEmptyDraftWithoutVersion()
    {
        var result = service.save(owner, village, payload("[]", true), "test");
        assertTrue(result.created());
        assertEquals(request, result.draft().requestId());
        assertEquals(0, result.draft().version());
        verify(requests, never()).claimVersion(any(), any(), anyLong());
        verify(audit).write(eq(owner), eq(village), eq(request), eq("CONTENT_REQUEST_CREATED"),
                eq("VILLAGE_CONTENT_REQUEST"), eq(request), isNull(), any(), eq("DRAFT_CREATED"), eq("test"));
    }

    @Test void resumesWithStableIdsAndOriginalBaseline()
    {
        ContentChange old = existing();
        var result = service.save(owner, village, payload("[" + update("\"Second\"") + "]", false), "test");
        assertEquals(request, result.draft().requestId());
        assertEquals(old.getId(), result.draft().changes().getFirst().changeId());
        assertEquals("\"Published\"", old.getOldValue());
        assertEquals("\"Second\"", old.getNewValue());
        assertEquals(1, result.draft().version());
        verify(changes, never()).save(any());
    }

    @Test void preservesOmittedChanges()
    {
        ContentChange old = existing();
        service.save(owner, village, payload("[]", false), "test");
        assertEquals(1, rows.size());
        assertSame(old, rows.getFirst());
    }

    @Test void storesPartialChildAdditionAndMergesIt()
    {
        UUID id = UUID.randomUUID();
        ContentChange c = new ContentChange(request, ChangeOperation.ADD, TargetType.POPULATION_RECORD, id,
                null, null, "{\"referenceYear\":2017}", null);
        ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
        rows.add(c);
        var input = payload("[{\"operation\":\"ADD\",\"targetType\":\"POPULATION_RECORD\",\"targetId\":\"" +
                id + "\",\"newValue\":{\"notes\":\"unfinished\"}}]", false);
        var result = service.save(owner, village, input, "test");
        var value = result.draft().changes().getFirst().newValue();
        assertEquals(2017, value.path("referenceYear").asInt());
        assertEquals("unfinished", value.path("notes").asText());
        assertEquals(c.getId(), result.draft().changes().getFirst().changeId());
    }

    @Test void rejectsStaleVersion()
    {
        when(requests.claimVersion(request, owner, 0)).thenReturn(0);
        assertEquals(409, assertThrows(DraftException.class, () ->
                service.save(owner, village, payload("[]", false), "test")).getStatus().value());
        verifyNoInteractions(audit);
    }

    @Test void rejectsDuplicateDraft()
    {
        when(requests.existsByAssignedEditorIdAndVillageIdAndStatus(owner, village, "DRAFT")).thenReturn(true);
        assertEquals(409, assertThrows(DraftException.class, () ->
                service.save(owner, village, payload("[]", true), "test")).getStatus().value());
        verify(requests, never()).saveAndFlush(any());
    }

    @Test void rejectsDuplicateChanges()
    {
        assertEquals(400, assertThrows(DraftException.class, () -> service.save(owner, village,
                payload("[" + update("\"One\"") + "," + update("\"Two\"") + "]", false), "test")).getStatus().value());
        verify(changes, never()).save(any());
    }

    @Test void removesRedundantChangeAndPreservesRoot()
    {
        var old = existing();
        var result = service.save(owner, village, payload("[" + update("\"Published\"") + "]", false), "test");
        assertTrue(result.draft().changes().isEmpty());
        assertEquals(request, result.draft().requestId());
        verify(changes).delete(old);
        verify(audit).write(eq(owner), eq(village), eq(request), anyString(), eq("CONTENT_CHANGE"),
                eq(old.getId()), any(), isNull(), eq("EQUALS_PUBLISHED"), eq("test"));
    }

    @Test void removesOwnProposal()
    {
        var old = existing();
        var result = service.remove(owner, request, old.getId(), 0, "test");
        assertTrue(result.changes().isEmpty());
        assertEquals(1, result.version());
        verify(changes).delete(old);
    }

    @Test void hidesOtherOwnersDraft()
    {
        assertEquals(404, assertThrows(DraftException.class, () -> service.remove(
                UUID.randomUUID(), request, UUID.randomUUID(), 0, "test")).getStatus().value());
        verifyNoInteractions(audit);
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"PENDING_REVIEW", "REJECTED", "APPROVED", "WITHDRAWN", "CLOSED"})
    void rejectsNonDraftMutation(String status)
    {
        ReflectionTestUtils.setField(root, "status", status);
        assertEquals(409, assertThrows(DraftException.class, () -> service.save(
                owner, village, payload("[]", false), "test")).getStatus().value());
        verify(requests, never()).claimVersion(any(), any(), anyLong());
    }

    @Test void requiresRequestAndVersionTogether()
    {
        assertEquals(400, assertThrows(DraftException.class, () -> service.save(owner, village,
                new SaveVillageDraftRequest(request, null, List.of()), "test")).getStatus().value());
    }

    @Test void validatesAllChangesBeforeApplyingAny()
    {
        var ex = assertThrows(DraftException.class, () -> service.save(owner, village,
                payload("[" + update("null") + ",{\"targetType\":\"VILLAGE\",\"targetId\":\"" +
                        village + "\",\"fieldName\":\"englishName\",\"newValue\":\" \"}]", false), "test"));
        assertEquals(2, ex.getViolations().size());
        verify(changes, never()).save(any());
    }

    @Test void propagatesAuditFailure()
    {
        doThrow(new IllegalStateException("audit failure")).when(audit)
                .write(any(), any(), any(), anyString(), anyString(), any(), any(), any(), anyString(), anyString());
        assertThrows(IllegalStateException.class, () -> service.save(owner, village, payload("[]", false), "test"));
    }

    @Test void validatesAbsentSourceAndDuplicateReferences()
    {
        String ref = "{\"sourceId\":\"" + UUID.randomUUID() + "\"}";
        String change = update("\"New\"").replace("}", ",\"citations\":[" + ref + "," + ref + "]}");
        var ex = assertThrows(DraftException.class, () -> service.save(
                owner, village, payload("[" + change + "]", false), "test"));
        assertTrue(ex.getViolations().stream().anyMatch(v -> v.message().contains("Duplicate")));
        assertTrue(ex.getViolations().stream().anyMatch(v -> v.message().contains("Source not found")));
    }
}
