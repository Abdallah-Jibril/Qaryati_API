package ps.qaryati.api.geography.governorate.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.geography.governorate.domain.Governorate;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional(readOnly = true)
class GovernorateRepositoryIntegrationTest extends PostgresIntegrationTest
{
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

        assertEquals(16, governorates.size());
        assertEquals(expectedEnglishNames, actualEnglishNames);
        assertTrue(governorates.stream().allMatch(
                governorate -> governorate.getId() != null
        ));
    }
}
