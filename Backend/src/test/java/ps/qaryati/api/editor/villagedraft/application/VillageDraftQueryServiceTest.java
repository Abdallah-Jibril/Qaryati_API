package ps.qaryati.api.editor.villagedraft.application;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.*;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.domain.*;
import ps.qaryati.api.editor.villagedraft.infrastructure.*;
import ps.qaryati.api.reference.source.infrastructure.SourceCitationRepository;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class VillageDraftQueryServiceTest
{
    private final UUID owner = UUID.randomUUID(), village = UUID.randomUUID(), id = UUID.randomUUID();
    private final VillageContentRequestRepository requests = mock(VillageContentRequestRepository.class);
    private final ContentChangeRepository changes = mock(ContentChangeRepository.class);
    private final SourceCitationRepository citations = mock(SourceCitationRepository.class);
    private final VillageTargetReader targets = mock(VillageTargetReader.class);
    private final VillageDraftContext context = new VillageDraftContext("بتير", "Battir", UUID.randomUUID(),
            "Northwest of Bethlehem", null, null);
    private final VillageDraftQueryService service = new VillageDraftQueryService(requests, changes, citations,
            new VillageDraftMapper(JsonMapper.builder().build()), targets);
    private VillageContentRequest root()
    {
        var root = new VillageContentRequest(village, owner);
        ReflectionTestUtils.setField(root, "id", id);
        return root;
    }

    @Test void readsOwnedEmptyDraftWithoutCitationQuery()
    {
        when(requests.findByIdAndAssignedEditorId(id, owner)).thenReturn(Optional.of(root()));
        when(targets.draftVillageContext(village)).thenReturn(context);
        var draft = service.get(owner, id);
        assertEquals(id, draft.requestId());
        assertEquals(context, draft.village());
        verifyNoInteractions(citations);
    }
    @Test void hidesOtherOwnersAndMissingRequests()
    {
        var failure = assertThrows(DraftException.class, () -> service.get(owner, id));
        assertEquals(404, failure.getStatus().value());
        verifyNoInteractions(changes, citations, targets);
    }
    @Test void refusesOtherWorkflowRequestTypes()
    {
        var root = root();
        ReflectionTestUtils.setField(root, "type", "NEW_VILLAGE");
        when(requests.findByIdAndAssignedEditorId(id, owner)).thenReturn(Optional.of(root));
        assertEquals(409, assertThrows(DraftException.class, () -> service.get(owner, id)).getStatus().value());
    }
    @Test void usesStablePaginationAndOwnerFilter()
    {
        when(requests.findDrafts(eq(owner), eq(village), any())).thenReturn(new PageImpl<>(List.of(root())));
        when(targets.draftVillageContexts(anyList())).thenReturn(Map.of(village, context));
        var page = service.list(owner, new VillageDraftSearchRequest(village, null, null));
        assertEquals(1, page.totalElements());
        assertEquals(context, page.content().getFirst().village());
        verify(requests).findDrafts(eq(owner), eq(village), argThat(p -> p.getPageNumber() == 0
                && p.getPageSize() == 20 && p.getSort().equals(
                Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id")))));
    }
}
