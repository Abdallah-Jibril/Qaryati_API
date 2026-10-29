package ps.qaryati.api.geography.village.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class VillageRepositoryIntegrationTest {

    @Autowired
    private VillageRepository villageRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID insertVillage(String status) {

        UUID villageId = UUID.randomUUID();

        UUID governorateId = jdbcTemplate.queryForObject(
                "SELECT id FROM governorates LIMIT 1",
                UUID.class
        );

        assertNotNull(governorateId);

        jdbcTemplate.update(
                """
                INSERT INTO villages (
                    id,
                    governorate_id,
                    arabic_name,
                    english_name,
                    status
                )
                VALUES (?, ?, ?, ?, ?)
                """,
                villageId,
                governorateId,
                "قرية اختبار",
                "Test Village",
                status
        );

        return villageId;
    }

    @Test
    void shouldFindPublishedVillageById() {

        UUID villageId = insertVillage("PUBLISHED");

        var result = villageRepository.findByIdAndStatus(
                villageId,
                "PUBLISHED"
        );

        assertTrue(result.isPresent());
        assertEquals(villageId, result.get().getId());
        assertEquals("PUBLISHED", result.get().getStatus());
    }

    @Test
    void shouldNotReturnDraftVillage() {

        UUID villageId = insertVillage("DRAFT");

        var result = villageRepository.findByIdAndStatus(
                villageId,
                "PUBLISHED"
        );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldNotReturnArchivedVillage() {

        UUID villageId = insertVillage("ARCHIVED");

        var result = villageRepository.findByIdAndStatus(
                villageId,
                "PUBLISHED"
        );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldNotReturnNonExistingVillage() {

        UUID villageId = UUID.randomUUID();

        var result = villageRepository.findByIdAndStatus(
                villageId,
                "PUBLISHED"
        );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldNotReturnPendingReviewVillage() {

        UUID villageId = insertVillage("PENDING_REVIEW");

        var result = villageRepository.findByIdAndStatus(
                villageId,
                "PUBLISHED"
        );

        assertTrue(result.isEmpty());
    }
}