package ps.qaryati.api.reference.source.infrastructure;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.Source;
import ps.qaryati.api.reference.source.domain.SourceDetails;
import ps.qaryati.api.reference.source.domain.SourceType;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@Transactional
class SourceRepositoryIntegrationTest extends PostgresIntegrationTest
{
    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldSaveSourceUsingV1Schema()
    {
        Source savedSource = sourceRepository.save(source("Village history"));

        entityManager.flush();

        assertNotNull(savedSource.getId());
        assertNotNull(savedSource.getCreatedAt());
        assertNotNull(savedSource.getUpdatedAt());
    }

    @Test
    void shouldFindSourceById()
    {
        Source savedSource = sourceRepository.save(source("Archive record"));
        UUID sourceId = savedSource.getId();
        entityManager.flush();
        entityManager.clear();

        Source foundSource = sourceRepository.findById(sourceId).orElseThrow();

        assertEquals(sourceId, foundSource.getId());
        assertEquals(SourceType.BOOK, foundSource.getType());
        assertEquals("Archive record", foundSource.getTitle());
        assertEquals(AuthorityType.LOCAL_INSTITUTION, foundSource.getAuthorityType());
    }

    @Test
    void shouldFindSourcesOrderedByTitle()
    {
        Source lastSource = sourceRepository.save(source("Zulu source"));
        Source firstSource = sourceRepository.save(source("Alpha source"));
        Source middleSource = sourceRepository.save(source("Middle source"));
        Set<UUID> sourceIds = Set.of(
                firstSource.getId(),
                middleSource.getId(),
                lastSource.getId()
        );
        entityManager.flush();
        entityManager.clear();

        List<String> titles = sourceRepository.findAllByOrderByTitleAsc()
                .stream()
                .filter(source -> sourceIds.contains(source.getId()))
                .map(Source::getTitle)
                .toList();

        assertEquals(
                List.of("Alpha source", "Middle source", "Zulu source"),
                titles
        );
    }

    private static Source source(String title)
    {
        return new Source(new SourceDetails(
                SourceType.BOOK,
                title,
                AuthorityType.LOCAL_INSTITUTION,
                "Local Historian",
                "Village Archive",
                2024,
                "https://example.com/source",
                "Repository integration test"
        ));
    }
}
