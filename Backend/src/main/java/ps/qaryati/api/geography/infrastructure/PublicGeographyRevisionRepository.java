package ps.qaryati.api.geography.infrastructure;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class PublicGeographyRevisionRepository
{
    // PostgreSQL assigns xmin to each row version, including changes made outside the application.
    private static final String GOVERNORATES_REVISION = """
            SELECT COALESCE(string_agg(id::text || ':' || xmin::text, ',' ORDER BY id), '')
            FROM governorates
            """;

    private static final String PUBLISHED_VILLAGE_REVISION = """
            SELECT xmin::text
            FROM villages
            WHERE id = ? AND status = 'PUBLISHED'
            """;

    private static final String PUBLISHED_TIMELINE_REVISION = """
            SELECT concat(v.xmin, ':', (
                SELECT string_agg(e.id::text || ':' || e.xmin::text, ',' ORDER BY e.id)
                FROM historical_events e
                WHERE e.village_id = v.id
            ))
            FROM villages v
            WHERE v.id = ? AND v.status = 'PUBLISHED'
            """;

    private final JdbcTemplate jdbc;

    public String governoratesRevision()
    {
        return jdbc.queryForObject(GOVERNORATES_REVISION, String.class);
    }

    public Optional<PublishedVillageRevision> findPublishedVillageRevision(UUID villageId)
    {
        return findPublishedRevision(PUBLISHED_VILLAGE_REVISION, villageId);
    }

    public Optional<PublishedVillageRevision> findPublishedTimelineRevision(UUID villageId)
    {
        return findPublishedRevision(PUBLISHED_TIMELINE_REVISION, villageId);
    }

    private Optional<PublishedVillageRevision> findPublishedRevision(String sql, UUID villageId)
    {
        return jdbc.query(sql, (row, index) -> new PublishedVillageRevision(villageId, row.getString(1)), villageId)
                .stream().findFirst();
    }

    public record PublishedVillageRevision(UUID villageId, String revision) {}
}
