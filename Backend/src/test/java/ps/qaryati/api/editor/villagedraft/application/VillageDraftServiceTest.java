package ps.qaryati.api.editor.villagedraft.application;

import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.domain.*;
import ps.qaryati.api.editor.villagedraft.infrastructure.*;
import ps.qaryati.api.reference.source.domain.*;
import ps.qaryati.api.reference.source.infrastructure.*;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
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
    private final StaffUserRepository staffUsers = mock(StaffUserRepository.class);
    private final AssignedNewVillageRepository assignedNewVillages = mock(AssignedNewVillageRepository.class);
    private final CitationAssessmentHistoryRepository assessmentHistory = mock(CitationAssessmentHistoryRepository.class);
    private final VillageContentRequest root = new VillageContentRequest(village, owner);
    private final List<ContentChange> rows = new ArrayList<>();
    private VillageDraftService service;

    @BeforeEach void setup()
    {
        ReflectionTestUtils.setField(root, "id", request);
        var validator = new ContentChangeValidator();
        service = new VillageDraftService(requests, changes, citations, sources, targets, validator,
                Validation.buildDefaultValidatorFactory().getValidator(), new VillageDraftMapper(json), json, audit,
                staffUsers, assignedNewVillages, assessmentHistory);
        when(staffUsers.findLockedById(owner)).thenReturn(Optional.of(
                new StaffUser(owner, "Test Editor", "editor@example.test", "unused-hash", StaffRole.EDITOR)));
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

    @Test void assignedNewVillageUsesExistingProposalPipelineWithoutPublishing()
    {
        ReflectionTestUtils.setField(root, "type", "NEW_VILLAGE");
        when(assignedNewVillages.claimVersion(request, owner, 0)).thenAnswer(call -> {
            ReflectionTestUtils.setField(root, "version", 1L);
            return 1;
        });
        var saved = service.saveAssignedNewVillage(owner, request,
                new SaveVillageDraftRequest(null, 0L, List.of()), "edt10-test");
        assertEquals(request, saved.requestId());
        assertEquals("DRAFT", saved.status());
        assertEquals(1L, saved.version());
        verify(targets).requireAssignedDraftVillage(village);
        verify(assignedNewVillages).claimVersion(request, owner, 0);
        verify(audit).write(any(), argThat(event -> "CONTENT_REQUEST_UPDATED".equals(event.action())), any(), any());
        verifyNoInteractions(sources);
    }

    @Test void assignedNewVillageRejectsWrongTypeAndStaleVersion()
    {
        var input = new SaveVillageDraftRequest(null, 0L, List.of());
        assertEquals("QRY-EDT-NOT-DRAFT", assertThrows(DraftException.class,
                () -> service.saveAssignedNewVillage(owner, request, input, "edt10-test")).getCode());
        ReflectionTestUtils.setField(root, "type", "NEW_VILLAGE");
        assertEquals("QRY-EDT-STALE-VERSION", assertThrows(DraftException.class,
                () -> service.saveAssignedNewVillage(owner, request, input, "edt10-test")).getCode());
        verifyNoInteractions(audit);
    }

    @Test void assignedNewVillageRejectsMismatchedRequestAndMissingVersionBeforeMutation()
    {
        ReflectionTestUtils.setField(root, "type", "NEW_VILLAGE");
        var mismatched = new SaveVillageDraftRequest(UUID.randomUUID(), 0L, List.of());
        assertEquals(400, assertThrows(DraftException.class, () ->
                service.saveAssignedNewVillage(owner, request, mismatched, "edt10-test")).getStatus().value());
        var missingVersion = new SaveVillageDraftRequest(null, null, List.of());
        assertEquals(400, assertThrows(DraftException.class, () ->
                service.saveAssignedNewVillage(owner, request, missingVersion, "edt10-test")).getStatus().value());
        verifyNoInteractions(assignedNewVillages, audit);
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
        ContentChange c = new ContentChange(request, ChangeOperation.UPDATE, TargetType.VILLAGE, village, "historicalOverview",
                new ContentChange.Values("\"Published\"", "\"First\"", null));
        ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
        rows.add(c);
        return c;
    }

    @Test void deleteDraftRequiresOwnershipAndDraftState()
    {
        when(requests.findById(request)).thenReturn(Optional.of(root));
        for (String status : List.of("PENDING_REVIEW", "APPROVED", "CLOSED", "REJECTED", "WITHDRAWN"))
        {
            ReflectionTestUtils.setField(root, "status", status);
            assertEquals("QRY-EDT-NOT-DRAFT", assertThrows(DraftException.class,
                    () -> service.deleteDraft(owner, request, 0, "unit")).getCode());
        }
        ReflectionTestUtils.setField(root, "status", "DRAFT");
        ReflectionTestUtils.setField(root, "createdByStaffId", UUID.randomUUID());
        assertEquals("QRY-EDT-NOT-DRAFT", assertThrows(DraftException.class,
                () -> service.deleteDraft(owner, request, 0, "unit")).getCode());
        ReflectionTestUtils.setField(root, "createdByStaffId", owner);
        UUID otherOwner = UUID.randomUUID();
        assertEquals(403, assertThrows(DraftException.class,
                () -> service.deleteDraft(otherOwner, request, 0, "unit")).getStatus().value());
        assertEquals("QRY-VAL-001", assertThrows(DraftException.class,
                () -> service.deleteDraft(owner, request, -1, "unit")).getCode());
        UUID missingRequest = UUID.randomUUID();
        assertEquals(404, assertThrows(DraftException.class,
                () -> service.deleteDraft(owner, missingRequest, 0, "unit")).getStatus().value());
        verify(requests, never()).deleteClaimed(any(), any(), anyLong());
    }

    @Test void deletesEligibleEmptyDraftAndAuditsItsPreviousVersion()
    {
        when(requests.findById(request)).thenReturn(Optional.of(root));
        when(requests.deleteClaimed(request, owner, 1L)).thenReturn(1);

        service.deleteDraft(owner, request, 0, "edt05-test");

        verify(requests).claimVersion(request, owner, 0);
        verify(requests).deleteClaimed(request, owner, 1L);
        verify(audit).write(any(AuditContext.class),
                eq(new AuditEvent("CONTENT_REQUEST_DELETED", "VILLAGE_CONTENT_REQUEST", request, "DRAFT_DELETED")),
                argThat(before -> before instanceof VillageDraftResponse draft
                        && draft.version() == 0 && draft.changes().isEmpty()), isNull());
    }

    @Test void rejectsReviewHistoryFromCounterOrStoredReview()
    {
        when(requests.findById(request)).thenReturn(Optional.of(root));
        ReflectionTestUtils.setField(root, "currentReviewCycle", 1);
        assertEquals("QRY-EDT-REVIEW-HISTORY", assertThrows(DraftException.class,
                () -> service.deleteDraft(owner, request, 0, "test")).getCode());
        ReflectionTestUtils.setField(root, "currentReviewCycle", 0);
        when(requests.hasReviewHistory(request)).thenReturn(true);
        assertEquals("QRY-EDT-REVIEW-HISTORY", assertThrows(DraftException.class,
                () -> service.deleteDraft(owner, request, 0, "test")).getCode());
        verify(requests, never()).claimVersion(any(), any(), anyLong());
    }

    @Test void rejectsStaleClaimAndConcurrentDelete()
    {
        when(requests.findById(request)).thenReturn(Optional.of(root));
        when(requests.claimVersion(request, owner, 0)).thenReturn(0);
        assertEquals("QRY-EDT-STALE-VERSION", assertThrows(DraftException.class,
                () -> service.deleteDraft(owner, request, 0, "test")).getCode());
        verifyNoInteractions(audit);

        when(requests.claimVersion(request, owner, 0)).thenAnswer(call ->
        { ReflectionTestUtils.setField(root, "version", 1L); return 1; });
        assertEquals("QRY-EDT-STALE-VERSION", assertThrows(DraftException.class,
                () -> service.deleteDraft(owner, request, 0, "test")).getCode());
        verify(requests).deleteClaimed(request, owner, 1L);
    }

    @Test void rejectsAppliedChangesBeforeDeletion()
    {
        when(requests.findById(request)).thenReturn(Optional.of(root));
        ContentChange applied = existing();
        ReflectionTestUtils.setField(applied, "appliedAt", java.time.Instant.now());
        assertEquals("QRY-EDT-CHANGE-APPLIED", assertThrows(DraftException.class,
                () -> service.deleteDraft(owner, request, 0, "test")).getCode());
        verify(requests, never()).deleteClaimed(any(), any(), anyLong());
        verifyNoInteractions(audit);
    }

    @Test void createsEmptyDraftWithoutVersion()
    {
        var result = service.save(owner, village, payload("[]", true), "test");
        assertTrue(result.created());
        assertEquals(request, result.draft().requestId());
        assertEquals(0, result.draft().version());
        verify(requests, never()).claimVersion(any(), any(), anyLong());
        verify(audit).write(eq(new AuditContext(owner, village, request, "test")),
                eq(new AuditEvent("CONTENT_REQUEST_CREATED", "VILLAGE_CONTENT_REQUEST", request, "DRAFT_CREATED")), isNull(), any());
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

    @Test void rejectsDraftCreationAfterTheEditorsRoleChanges()
    {
        when(staffUsers.findLockedById(owner)).thenReturn(Optional.of(
                new StaffUser(owner, "Test Revisor", "revisor@example.test", "unused-hash", StaffRole.REVISOR)));
        var input = payload("[]", true);
        assertThrows(AccessDeniedException.class, () -> service.save(owner, village, input, "test"));
        verify(requests, never()).saveAndFlush(any());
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
        ContentChange c = new ContentChange(request, ChangeOperation.ADD, TargetType.POPULATION_RECORD, id, null,
                new ContentChange.Values(null, "{\"referenceYear\":2017}", null));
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
        var input = payload("[]", false);
        assertEquals(409, assertThrows(DraftException.class, () ->
                service.save(owner, village, input, "test")).getStatus().value());
        verifyNoInteractions(audit);
    }

    @Test void rejectsDuplicateDraft()
    {
        when(requests.existsByAssignedEditorIdAndVillageIdAndStatus(owner, village, "DRAFT")).thenReturn(true);
        var input = payload("[]", true);
        assertEquals(409, assertThrows(DraftException.class, () ->
                service.save(owner, village, input, "test")).getStatus().value());
        verify(requests, never()).saveAndFlush(any());
    }

    @Test void rejectsDuplicateChanges()
    {
        var input = payload("[" + update("\"One\"") + "," + update("\"Two\"") + "]", false);
        assertEquals(400, assertThrows(DraftException.class, () -> service.save(owner, village,
                input, "test")).getStatus().value());
        verify(changes, never()).save(any());
    }

    @Test void removesRedundantChangeAndPreservesRoot()
    {
        var old = existing();
        var result = service.save(owner, village, payload("[" + update("\"Published\"") + "]", false), "test");
        assertTrue(result.draft().changes().isEmpty());
        assertEquals(request, result.draft().requestId());
        verify(changes).delete(old);
        verify(audit).write(eq(new AuditContext(owner, village, request, "test")),
                eq(new AuditEvent("CONTENT_REQUEST_UPDATED", "CONTENT_CHANGE", old.getId(), "EQUALS_PUBLISHED")), any(), isNull());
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
        UUID otherOwner = UUID.randomUUID();
        UUID changeId = UUID.randomUUID();
        assertEquals(404, assertThrows(DraftException.class, () -> service.remove(
                otherOwner, request, changeId, 0, "test")).getStatus().value());
        verifyNoInteractions(audit);
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"PENDING_REVIEW", "REJECTED", "APPROVED", "WITHDRAWN", "CLOSED"})
    void rejectsNonDraftMutation(String status)
    {
        ReflectionTestUtils.setField(root, "status", status);
        var input = payload("[]", false);
        assertEquals(409, assertThrows(DraftException.class, () -> service.save(
                owner, village, input, "test")).getStatus().value());
        verify(requests, never()).claimVersion(any(), any(), anyLong());
    }

    @Test void requiresRequestAndVersionTogether()
    {
        var input = new SaveVillageDraftRequest(request, null, List.of());
        assertEquals(400, assertThrows(DraftException.class, () -> service.save(owner, village,
                input, "test")).getStatus().value());
    }

    @Test void validatesAllChangesBeforeApplyingAny()
    {
        var input = payload("[" + update("null") + ",{\"targetType\":\"VILLAGE\",\"targetId\":\"" +
                        village + "\",\"fieldName\":\"englishName\",\"newValue\":\" \"}]", false);
        var ex = assertThrows(DraftException.class, () -> service.save(owner, village,
                input, "test"));
        assertEquals(2, ex.getViolations().size());
        verify(changes, never()).save(any());
    }

    @Test void propagatesAuditFailure()
    {
        doThrow(new IllegalStateException("audit failure")).when(audit)
                .write(any(), any(), any(), any());
        var input = payload("[]", false);
        assertThrows(IllegalStateException.class, () -> service.save(owner, village, input, "test"));
    }

    @Test void validatesComposedYearPairAcrossChangesBeforePersistence()
    {
        UUID child = UUID.randomUUID();
        when(targets.read(TargetType.HISTORICAL_EVENT, child, village))
                .thenReturn(json.createObjectNode().put("startYear", 1800).put("endYear", 2000));
        String prefix = "{\"targetType\":\"HISTORICAL_EVENT\",\"targetId\":\"" + child + "\",\"fieldName\":\"";
        var input = payload("[" + prefix + "startYear\",\"newValue\":1900}," + prefix +
                        "endYear\",\"newValue\":1850}]", false);
        var ex = assertThrows(DraftException.class, () -> service.save(owner, village,
                input, "test"));
        assertEquals("changes[HISTORICAL_EVENT:" + child + "]", ex.getViolations().getFirst().field());
        verify(targets, times(1)).read(TargetType.HISTORICAL_EVENT, child, village);
        verify(changes, never()).save(any());
        verifyNoInteractions(audit);
    }

    @Test void preservesCitationErrorPathsAndValidationOrder()
    {
        String ref = "{\"unknown\":true,\"sourceId\":\"bad\"}";
        String change = update("\"New\"").replace("}", ",\"citations\":[" + ref + ",42]}");
        var input = payload("[" + change + "]", false);
        var ex = assertThrows(DraftException.class, () -> service.save(owner, village,
                input, "test"));
        assertEquals(List.of("changes[0].citations[0].unknown", "changes[0].citations[0].sourceId",
                "changes[0].citations[1]"), ex.getViolations().stream().map(v -> v.field()).toList());
        verify(changes, never()).save(any());
        verifyNoInteractions(audit);
    }

    @Test void preservesMissingUpdateValueAndAddObjectErrorPaths()
    {
        String missingValue = update("\"New\"").replace(",\"newValue\":\"New\"", "");
        String addition = "{\"operation\":\"ADD\",\"targetType\":\"POPULATION_RECORD\",\"targetId\":\"" +
                UUID.randomUUID() + "\",\"newValue\":42}";
        var input = payload("[" + missingValue + "," + addition + "]", false);
        var ex = assertThrows(DraftException.class, () -> service.save(owner, village,
                input, "test"));
        assertEquals(List.of("changes[0].newValue", "changes[1].newValue"),
                ex.getViolations().stream().map(v -> v.field()).toList());
        verify(changes, never()).save(any());
    }

    @Test void validatesAbsentSourceAndDuplicateReferences()
    {
        String ref = "{\"sourceId\":\"" + UUID.randomUUID() + "\"}";
        String change = update("\"New\"").replace("}", ",\"citations\":[" + ref + "," + ref + "]}");
        var input = payload("[" + change + "]", false);
        var ex = assertThrows(DraftException.class, () -> service.save(
                owner, village, input, "test"));
        assertTrue(ex.getViolations().stream().anyMatch(v -> v.message().contains("Duplicate")));
        assertTrue(ex.getViolations().stream().anyMatch(v -> v.message().contains("Source not found")));
    }
}
