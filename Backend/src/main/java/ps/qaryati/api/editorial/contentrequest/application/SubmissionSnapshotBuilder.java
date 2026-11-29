package ps.qaryati.api.editorial.contentrequest.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.editorial.contentrequest.domain.ContentChange;
import ps.qaryati.api.reference.source.domain.Source;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import ps.qaryati.api.review.reviewcycle.domain.snapshot.*;
import tools.jackson.databind.ObjectMapper;
import java.util.*;

@Component
@RequiredArgsConstructor
public class SubmissionSnapshotBuilder
{
    private final ObjectMapper json;

    public ContentSnapshot content(List<ContentChange> changes)
    {
        return ContentSnapshot.versionOne(changes.stream().map(change -> new ContentChangeSnapshot(
                change.getId(), change.getOperation().name(), change.getTargetType().name(),
                change.getTargetRecordId(), change.getFieldName(),
                change.getOldValue() == null ? null : json.readTree(change.getOldValue()),
                change.getNewValue() == null ? null : json.readTree(change.getNewValue()),
                change.getChangeReason(), change.getConflictKey())).toList());
    }

    public SourceSnapshot sources(List<SourceCitation> citations, Collection<Source> sources)
    {
        Map<UUID, Source> byId = new HashMap<>();
        sources.forEach(source -> byId.put(source.getId(), source));
        return SourceSnapshot.versionOne(citations.stream().map(citation -> {
            Source source = Objects.requireNonNull(byId.get(citation.getSourceId()), "Citation source is missing");
            return new SourceCitationSnapshot(citation.getId(), citation.getContentChangeId(), source.getId(),
                    source.getType().name(), source.getTitle(), source.getAuthorityType().name(),
                    source.getAuthor(), source.getPublisher(), source.getPublicationYear(), source.getUrl(),
                    source.getNotes(), citation.getPageNumber(), citation.getSectionName(),
                    citation.getReferenceNote());
        }).toList());
    }
}
