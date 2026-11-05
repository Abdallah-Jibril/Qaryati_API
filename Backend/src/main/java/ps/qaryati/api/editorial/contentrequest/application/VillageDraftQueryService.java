package ps.qaryati.api.editorial.contentrequest.application;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.domain.*;
import ps.qaryati.api.editorial.contentrequest.infrastructure.*;
import ps.qaryati.api.reference.source.infrastructure.SourceCitationRepository;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class VillageDraftQueryService
{
    private final VillageContentRequestRepository requests;
    private final ContentChangeRepository changes;
    private final SourceCitationRepository citations;
    private final VillageDraftMapper mapper;

    public VillageDraftResponse get(UUID owner, UUID requestId)
    {
        VillageContentRequest request = requests.findByIdAndAssignedEditorId(requestId, owner)
                .orElseThrow(DraftException::notFound);
        requireDraft(request);
        var rows = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(requestId);
        return mapper.draft(request, rows, rows.isEmpty() ? List.of() :
                citations.findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(rows.stream().map(ContentChange::getId).toList()));
    }

    public VillageDraftPageResponse list(UUID owner, VillageDraftSearchRequest search)
    {
        Page<VillageContentRequest> page = requests.findDrafts(owner, search.villageId(),
                PageRequest.of(search.page(), search.size(), Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id"))));
        return new VillageDraftPageResponse(page.getContent().stream().map(mapper::summary).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    static void requireDraft(VillageContentRequest request)
    {
        if (!"DRAFT".equals(request.getStatus()) || !"UPDATE_VILLAGE".equals(request.getType()))
            throw DraftException.conflict("QRY-EDT-NOT-DRAFT");
    }
}
