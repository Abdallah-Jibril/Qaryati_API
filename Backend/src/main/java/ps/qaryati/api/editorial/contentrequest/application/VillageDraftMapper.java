package ps.qaryati.api.editorial.contentrequest.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.domain.*;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import tools.jackson.databind.ObjectMapper;
import java.util.*;

@Component
@RequiredArgsConstructor
public class VillageDraftMapper
{
    private final ObjectMapper mapper;

    public ContentChangeResponse change(ContentChange change, List<SourceCitation> citations)
    {
        return new ContentChangeResponse(change.getId(), change.getOperation(), change.getTargetType(),
                change.getTargetRecordId(), change.getFieldName(),
                change.getOldValue() == null ? null : mapper.readTree(change.getOldValue()),
                mapper.readTree(change.getNewValue()), change.getChangeReason(),
                citations.stream().map(this::citation).toList());
    }

    public SourceCitationResponse citation(SourceCitation citation)
    {
        return new SourceCitationResponse(citation.getId(), citation.getSourceId(), citation.getReferenceNote(),
                citation.getPageNumber(), citation.getSectionName());
    }

    public VillageDraftResponse draft(VillageContentRequest request, List<ContentChange> changes,
                                      List<SourceCitation> citations)
    {
        return new VillageDraftResponse(request.getId(), request.getVillageId(), request.getStatus(),
                request.getVersion(), changes.stream().map(c -> change(c, citations.stream()
                        .filter(s -> s.getContentChangeId().equals(c.getId())).toList())).toList(),
                request.getCreatedAt(), request.getUpdatedAt());
    }

    public VillageDraftSummaryResponse summary(VillageContentRequest request)
    {
        return new VillageDraftSummaryResponse(request.getId(), request.getVillageId(), request.getStatus(),
                request.getVersion(), request.getCreatedAt(), request.getUpdatedAt());
    }
}
