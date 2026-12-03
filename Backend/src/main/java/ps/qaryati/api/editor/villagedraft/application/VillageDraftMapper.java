package ps.qaryati.api.editor.villagedraft.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.domain.*;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import tools.jackson.databind.ObjectMapper;
import java.util.*;

/** Maps draft, change, and citation records into the editor’s response model. */
@Component
@RequiredArgsConstructor
public class VillageDraftMapper
{
    private final ObjectMapper mapper;

    /**
     * Maps a proposed change and its citations to the editor’s response model.
     *
     * @param change the change supplied to this operation
     * @param citations the citations included in this operation
     * @return the resulting content change response
     */
    public ContentChangeResponse change(ContentChange change, List<SourceCitation> citations)
    {
        return new ContentChangeResponse(change.getId(), change.getOperation(), change.getTargetType(),
                change.getTargetRecordId(), change.getFieldName(),
                change.getOldValue() == null ? null : mapper.readTree(change.getOldValue()),
                mapper.readTree(change.getNewValue()), change.getChangeReason(),
                citations.stream().map(this::citation).toList());
    }

    /**
     * Maps a citation record to the details shown with a proposed change.
     *
     * @param citation the citation supplied to this operation
     * @return the resulting source citation response
     */
    public SourceCitationResponse citation(SourceCitation citation)
    {
        return new SourceCitationResponse(citation.getId(), citation.getSourceId(), citation.getReferenceNote(),
                citation.getPageNumber(), citation.getSectionName());
    }

    /**
     * Assembles the draft response with its ordered changes and citations.
     *
     * @param request the request values validated before applying the operation
     * @param changes the changes included in this operation
     * @param citations the citations included in this operation
     * @return the resulting village draft response
     */
    public VillageDraftResponse draft(VillageContentRequest request, List<ContentChange> changes,
                                      List<SourceCitation> citations)
    {
        return draft(request, changes, citations, null);
    }

    /** Assembles a draft read with the village information and ordered changes. */
    public VillageDraftResponse draft(VillageContentRequest request, List<ContentChange> changes,
                                      List<SourceCitation> citations, VillageDraftContext village)
    {
        return new VillageDraftResponse(request.getId(), request.getVillageId(), request.getStatus(),
                request.getVersion(), changes.stream().map(c -> change(c, citations.stream()
                        .filter(s -> s.getContentChangeId().equals(c.getId())).toList())).toList(),
                request.getCreatedAt(), request.getUpdatedAt(), village);
    }

    /** Builds the compact draft response used while saving and applying changes. */
    public VillageDraftSummaryResponse summary(VillageContentRequest request)
    {
        return summary(request, null);
    }

    /**
     * Builds the compact draft representation used in the editor’s list.
     *
     * @param request the request values validated before applying the operation
     * @param village the village information for the authorized request
     * @return the resulting village draft summary response
     */
    public VillageDraftSummaryResponse summary(VillageContentRequest request, VillageDraftContext village)
    {
        return new VillageDraftSummaryResponse(request.getId(), request.getVillageId(), request.getStatus(),
                request.getVersion(), request.getCreatedAt(), request.getUpdatedAt(), village);
    }
}
