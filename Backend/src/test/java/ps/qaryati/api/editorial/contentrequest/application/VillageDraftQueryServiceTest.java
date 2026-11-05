package ps.qaryati.api.editorial.contentrequest.application;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.*;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.domain.*;
import ps.qaryati.api.editorial.contentrequest.infrastructure.*;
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
    private final VillageDraftQueryService service = new VillageDraftQueryService(requests, changes, citations,
            new VillageDraftMapper(JsonMapper.builder().build()));
    private VillageContentRequest root()
    {
        var root = new VillageContentRequest(village, owner);
        ReflectionTestUtils.setField(root, "id", id);
        return root;
    }

    @Test void readsOwnedEmptyDraftWithoutCitationQuery()
    {
        when(requests.findByIdAndAssignedEditorId(id, owner)).thenReturn(Optional.of(root()));
        assertEquals(id, service.get(owner, id).requestId());
        verifyNoInteractions(citations);
    }
    @Test void hidesOtherOwnersAndMissingRequests()
    {
        var failure = assertThrows(DraftException.class, () -> service.get(owner, id));
        assertEquals(404, failure.getStatus().value());
        verifyNoInteractions(changes, citations);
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
        var page = service.list(owner, new VillageDraftSearchRequest(village, null, null));
        assertEquals(1, page.totalElements());
        verify(requests).findDrafts(eq(owner), eq(village), argThat(p -> p.getPageNumber() == 0
                && p.getPageSize() == 20 && p.getSort().equals(
                Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id")))));
    }
}
