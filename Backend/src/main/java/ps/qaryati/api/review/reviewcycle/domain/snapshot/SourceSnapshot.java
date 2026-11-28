package ps.qaryati.api.review.reviewcycle.domain.snapshot;

import java.util.Comparator;
import java.util.List;

public record SourceSnapshot(int schemaVersion, List<SourceCitationSnapshot> citations)
{
    public static final int CURRENT_SCHEMA_VERSION = 1;

    public SourceSnapshot
    {
        if (schemaVersion != CURRENT_SCHEMA_VERSION)
            throw new IllegalArgumentException("Unsupported source snapshot schema version");
        citations = citations == null ? List.of() : citations.stream()
                .sorted(Comparator.comparing(citation -> citation.citationId().toString()))
                .toList();
    }

    public static SourceSnapshot versionOne(List<SourceCitationSnapshot> citations)
    {
        return new SourceSnapshot(CURRENT_SCHEMA_VERSION, citations);
    }
}
