package ps.qaryati.api.reference.source.application;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.Source;
import ps.qaryati.api.reference.source.domain.SourceDetails;
import ps.qaryati.api.reference.source.domain.SourceType;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SourceMapperTest
{
    @Test
    void shouldMapSourceToSummaryResponse()
    {
        UUID id = UUID.randomUUID();
        Source source = source(id, Instant.now(), Instant.now());

        SourceSummaryResponse response = SourceMapper.toSummary(source);

        assertEquals(
                new SourceSummaryResponse(
                        id,
                        SourceType.OFFICIAL_REPORT,
                        "Annual report",
                        AuthorityType.OFFICIAL,
                        "Research Unit",
                        "Local Institution",
                        2025
                ),
                response
        );
    }

    @Test
    void shouldMapSourceToDetailResponse()
    {
        UUID id = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-01-10T08:30:00Z");
        Instant updatedAt = Instant.parse("2026-02-15T12:45:00Z");
        Source source = source(id, createdAt, updatedAt);

        SourceDetailResponse response = SourceMapper.toDetail(source);

        assertEquals(
                new SourceDetailResponse(
                        id,
                        SourceType.OFFICIAL_REPORT,
                        "Annual report",
                        AuthorityType.OFFICIAL,
                        "Research Unit",
                        "Local Institution",
                        2025,
                        "https://example.com/report",
                        "Published annually",
                        createdAt,
                        updatedAt
                ),
                response
        );
    }

    @Test
    void shouldRejectNullSource()
    {
        assertThrows(NullPointerException.class, () -> SourceMapper.toSummary(null));
        assertThrows(NullPointerException.class, () -> SourceMapper.toDetail(null));
    }

    private static Source source(UUID id, Instant createdAt, Instant updatedAt)
    {
        Source source = new Source(new SourceDetails(
                SourceType.OFFICIAL_REPORT,
                "Annual report",
                AuthorityType.OFFICIAL,
                "Research Unit",
                "Local Institution",
                2025,
                "https://example.com/report",
                "Published annually"
        ));
        ReflectionTestUtils.setField(source, "id", id);
        ReflectionTestUtils.setField(source, "createdAt", createdAt);
        ReflectionTestUtils.setField(source, "updatedAt", updatedAt);
        return source;
    }
}
