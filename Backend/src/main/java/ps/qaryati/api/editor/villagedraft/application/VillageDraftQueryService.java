package ps.qaryati.api.editor.villagedraft.application;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.domain.*;
import ps.qaryati.api.editor.villagedraft.infrastructure.*;
import ps.qaryati.api.reference.source.infrastructure.SourceCitationRepository;
import java.util.*;

/** Reads village draft records within the caller’s applicable scope. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class VillageDraftQueryService
{
    private final VillageContentRequestRepository requests;
    private final ContentChangeRepository changes;
    private final SourceCitationRepository citations;
    private final VillageDraftMapper mapper;
    private final VillageTargetReader targets;

    /**
     * Reads the selected village draft record.
     *
     * @param owner the editor who owns the request
     * @param requestId the content request ID
     * @return the resulting village draft response
     */
    public VillageDraftResponse get(UUID owner, UUID requestId)
    {
        VillageContentRequest request = requests.findByIdAndAssignedEditorId(requestId, owner)
                .orElseThrow(DraftException::notFound);
        if (!"UPDATE_VILLAGE".equals(request.getType())
                || !("DRAFT".equals(request.getStatus()) || "REJECTED".equals(request.getStatus())))
            throw DraftException.conflict("QRY-EDT-NOT-DRAFT");
        var rows = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(requestId);
        return mapper.draft(request, rows, rows.isEmpty() ? List.of() :
                citations.findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(rows.stream().map(ContentChange::getId).toList()),
                targets.draftVillageContext(request.getVillageId()));
    }

    /**
     * Lists matching village draft records for the request.
     *
     * @param owner the editor who owns the request
     * @param search the filters and pagination selected by the caller
     * @return the resulting village draft page response
     */
    public VillageDraftPageResponse list(UUID owner, VillageDraftSearchRequest search)
    {
        Page<VillageContentRequest> page = requests.findDrafts(owner, search.villageId(),
                PageRequest.of(search.page(), search.size(), Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id"))));
        var villages = targets.draftVillageContexts(page.getContent());
        return new VillageDraftPageResponse(page.getContent().stream()
                .map(request -> mapper.summary(request, villages.get(request.getVillageId()))).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    /**
     * Requires draft before continuing the village draft operation.
     *
     * @param request the request values validated before applying the operation
     */
    static void requireDraft(VillageContentRequest request)
    {
        if (!"DRAFT".equals(request.getStatus()) || !"UPDATE_VILLAGE".equals(request.getType()))
            throw DraftException.conflict("QRY-EDT-NOT-DRAFT");
    }
}
