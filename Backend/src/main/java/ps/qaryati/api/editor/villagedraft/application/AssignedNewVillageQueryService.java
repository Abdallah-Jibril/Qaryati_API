package ps.qaryati.api.editor.villagedraft.application;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.domain.VillageContentRequest;
import ps.qaryati.api.shared.domain.BaseEntity;
import ps.qaryati.api.editor.villagedraft.infrastructure.*;
import ps.qaryati.api.reference.source.infrastructure.SourceCitationRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Reads assigned drafts within a consistent transaction and enforces editor ownership. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AssignedNewVillageQueryService
{
    private final AssignedNewVillageRepository assignments;
    private final VillageContentRequestRepository requests;
    private final ContentChangeRepository changes;
    private final SourceCitationRepository citations;
    private final VillageDraftMapper mapper;
    private final VillageTargetReader targets;
    private final AssignedVillageSuggestionEvidenceReader evidence;

    /** Lists the editor's open new-village assignments with stable pagination. */
    public VillageDraftPageResponse list(UUID editor, VillageDraftSearchRequest search)
    {
        var page = assignments.findOpen(editor, search.villageId(), PageRequest.of(search.page(), search.size(),
                Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id"))));
        var villages = targets.draftVillageContexts(page.getContent());
        return new VillageDraftPageResponse(page.getContent().stream()
                .map(request -> mapper.summary(request, villages.get(request.getVillageId()))).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    /** Loads the editor's assignment together with the draft changes and source citations. */
    public VillageDraftResponse get(UUID editor, UUID requestId)
    {
        return toDraft(requireAssignedDraft(editor, requestId));
    }

    public AssignedDraft getWithEvidence(UUID editor, UUID requestId)
    {
        var root = requireAssignedDraft(editor, requestId);
        return new AssignedDraft(toDraft(root), evidence.find(root.getOriginSuggestionId()));
    }

    public record AssignedDraft(VillageDraftResponse draft,
                                Optional<VillageSuggestionEvidenceResponse> evidence) { }

    private VillageContentRequest requireAssignedDraft(UUID editor, UUID requestId)
    {
        VillageContentRequest root = requests.findByIdAndAssignedEditorId(requestId, editor)
                .orElseThrow(DraftException::notFound);
        if (!"NEW_VILLAGE".equals(root.getType())
                || !("DRAFT".equals(root.getStatus()) || "REJECTED".equals(root.getStatus())))
            throw DraftException.conflict("QRY-EDT-NOT-DRAFT");
        return root;
    }

    private VillageDraftResponse toDraft(VillageContentRequest root)
    {
        var village = VillageDraftContext.from(targets.requireAssignedDraftVillageForRead(root.getVillageId()));
        var proposal = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(root.getId());
        return mapper.draft(root, proposal, proposal.isEmpty() ? List.of() :
                citations.findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(
                        proposal.stream().map(BaseEntity::getId).toList()), village);
    }
}
