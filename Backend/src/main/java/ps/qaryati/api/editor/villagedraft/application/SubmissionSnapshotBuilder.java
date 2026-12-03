package ps.qaryati.api.editor.villagedraft.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.editor.villagedraft.domain.ContentChange;
import ps.qaryati.api.reference.source.domain.Source;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.*;
import tools.jackson.databind.ObjectMapper;
import java.util.*;

/** Builds the versioned content and source snapshots attached to a review cycle. */
@Component
@RequiredArgsConstructor
public class SubmissionSnapshotBuilder
{
    private final ObjectMapper json;

    /** Captures the ordered draft operations and their old and proposed values. */
    public ContentSnapshot content(List<ContentChange> changes)
    {
        return ContentSnapshot.versionOne(changes.stream().map(change -> new ContentChangeSnapshot(
                change.getId(), change.getOperation().name(), change.getTargetType().name(),
                change.getTargetRecordId(), change.getFieldName(),
                change.getOldValue() == null ? null : json.readTree(change.getOldValue()),
                change.getNewValue() == null ? null : json.readTree(change.getNewValue()),
                change.getChangeReason(), change.getConflictKey())).toList());
    }

    /** Captures citation data and the linked source details as they were at submission. */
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
