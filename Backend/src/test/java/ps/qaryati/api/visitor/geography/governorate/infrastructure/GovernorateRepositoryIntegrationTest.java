package ps.qaryati.api.visitor.geography.governorate.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.visitor.geography.governorate.domain.Governorate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional(readOnly = true)
class GovernorateRepositoryIntegrationTest extends PostgresIntegrationTest
{
    private static final Set<String> SEEDED_CODES = Set.of(
            "BTH", "DEB", "GZA", "HBN", "JEN", "JRC", "JRS", "KYN",
            "NBS", "NGZ", "QLQ", "RBA", "RFH", "SLF", "TLK", "TUB");

    @Autowired
    private GovernorateRepository governorateRepository;

    @Test
    void shouldReadAllSeededGovernoratesOrderedByEnglishName()
    {
        List<Governorate> governorates =
                governorateRepository.findAllByOrderByEnglishNameAsc();

        List<String> actualEnglishNames = governorates
                .stream()
                .map(Governorate::getEnglishName)
                .toList();

        List<String> expectedEnglishNames =
                new ArrayList<>(actualEnglishNames);
        expectedEnglishNames.sort(String::compareTo);

        // Other integration tests can create governorates in the shared test database.
        Set<String> seededCodes = governorates.stream().map(Governorate::getCode)
                .filter(SEEDED_CODES::contains).collect(java.util.stream.Collectors.toSet());
        assertEquals(SEEDED_CODES, seededCodes);
        assertEquals(expectedEnglishNames, actualEnglishNames);
        assertTrue(governorates.stream().allMatch(
                governorate -> governorate.getId() != null
        ));
    }
}
