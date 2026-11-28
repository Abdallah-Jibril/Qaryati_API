package ps.qaryati.api.review.reviewcycle.domain.snapshot;

import java.util.Comparator;
import java.util.List;

public record ContentSnapshot(int schemaVersion, List<ContentChangeSnapshot> changes)
{
    public static final int CURRENT_SCHEMA_VERSION = 1;

    public ContentSnapshot
    {
        if (schemaVersion != CURRENT_SCHEMA_VERSION)
            throw new IllegalArgumentException("Unsupported content snapshot schema version");
        changes = changes == null ? List.of() : changes.stream()
                .sorted(Comparator.comparing(change -> change.changeId().toString()))
                .toList();
    }

    public static ContentSnapshot versionOne(List<ContentChangeSnapshot> changes)
    {
        return new ContentSnapshot(CURRENT_SCHEMA_VERSION, changes);
    }
}
