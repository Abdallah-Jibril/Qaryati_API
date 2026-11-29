package ps.qaryati.api.revisor.reviewrequest.domain.snapshot;

import java.util.Comparator;
import java.util.List;

/**
 * Versioned list of source citations frozen when a draft is submitted.
 *
 * @param schemaVersion the schema version supplied to this operation
 * @param citations the citations included in this operation
 */
public record SourceSnapshot(int schemaVersion, List<SourceCitationSnapshot> citations)
{
    public static final int CURRENT_SCHEMA_VERSION = 1;

    /**
     * Creates a source snapshot from the supplied values.
     *
     * @param schemaVersion the schema version supplied to this operation
     * @param citations the citations included in this operation
     */
    public SourceSnapshot
    {
        if (schemaVersion != CURRENT_SCHEMA_VERSION)
            throw new IllegalArgumentException("Unsupported source snapshot schema version");
        citations = citations == null ? List.of() : citations.stream()
                .sorted(Comparator.comparing(citation -> citation.citationId().toString()))
                .toList();
    }

    /**
     * Creates a source snapshot using the version-one storage schema.
     *
     * @param citations the citations included in this operation
     * @return the resulting source snapshot
     */
    public static SourceSnapshot versionOne(List<SourceCitationSnapshot> citations)
    {
        return new SourceSnapshot(CURRENT_SCHEMA_VERSION, citations);
    }
}
