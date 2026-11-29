package ps.qaryati.api.revisor.reviewrequest.domain.snapshot;

import java.util.Comparator;
import java.util.List;

/**
 * Versioned list of content changes frozen at submission time.
 *
 * @param schemaVersion the schema version supplied to this operation
 * @param changes the changes included in this operation
 */
public record ContentSnapshot(int schemaVersion, List<ContentChangeSnapshot> changes)
{
    public static final int CURRENT_SCHEMA_VERSION = 1;

    /**
     * Creates a content snapshot from the supplied values.
     *
     * @param schemaVersion the schema version supplied to this operation
     * @param changes the changes included in this operation
     */
    public ContentSnapshot
    {
        if (schemaVersion != CURRENT_SCHEMA_VERSION)
            throw new IllegalArgumentException("Unsupported content snapshot schema version");
        changes = changes == null ? List.of() : changes.stream()
                .sorted(Comparator.comparing(change -> change.changeId().toString()))
                .toList();
    }

    /**
     * Creates a content snapshot using the version-one storage schema.
     *
     * @param changes the changes included in this operation
     * @return the resulting content snapshot
     */
    public static ContentSnapshot versionOne(List<ContentChangeSnapshot> changes)
    {
        return new ContentSnapshot(CURRENT_SCHEMA_VERSION, changes);
    }
}
