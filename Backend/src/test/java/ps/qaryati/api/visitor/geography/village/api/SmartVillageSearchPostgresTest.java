package ps.qaryati.api.visitor.geography.village.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;

import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class SmartVillageSearchPostgresTest extends PostgresIntegrationTest
{
    private static final String PUBLISHED = "PUBLISHED";
    private static final String ENDPOINT = "/api/v1/geography/villages";
    private static final String TOTAL = "$.totalElements";
    private static final String FIRST_ID = "$.content[0].id";
    private static final String NAME = "Nabali";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    private MockMvc mvc;
    private UUID governorate;
    private UUID otherGovernorate;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        List<UUID> governorates = jdbc.queryForList("SELECT id FROM governorates ORDER BY id LIMIT 2", UUID.class);
        governorate = governorates.getFirst();
        otherGovernorate = governorates.getLast();
    }

    @Test
    void normalizesArabicWritingAndSearchesAlternativeAndHistoricalNames() throws Exception
    {
        UUID village = village(governorate, "قُـرْيَة لَيْلَى", "Laila Village", PUBLISHED);
        alternative(village, "إِسْكَاكَا", "AR", "HISTORICAL");
        alternative(village, "Al-Yasmine", "EN", "ALTERNATIVE");

        search("قريه ليلي").andExpect(jsonPath(FIRST_ID).value(village.toString()));
        search("اسكاكا").andExpect(jsonPath(FIRST_ID).value(village.toString()));
        search("  AL  YÁSMINE ").andExpect(jsonPath(FIRST_ID).value(village.toString()));
    }

    @Test
    void ordersExactMatchesBeforePartialMatchesAndTyposBeforePaginating() throws Exception
    {
        UUID exact = village(governorate, "نابالي الأولى", NAME, PUBLISHED);
        UUID alias = village(governorate, "قرية النابلة", "Old Nabala", PUBLISHED);
        UUID prefix = village(governorate, "مرج نابالي", "Nabali Mill", PUBLISHED);
        UUID partial = village(governorate, "نابالي السفلى", "Lower Nabali", PUBLISHED);
        UUID typo = village(governorate, "قرية نابالو", "Nabalu", PUBLISHED);
        alternative(alias, NAME, "EN", "HISTORICAL");
        alternative(alias, NAME, "EN", "ALTERNATIVE");

        assertVillageOrder(search(NAME).andExpect(jsonPath(TOTAL).value(5)), exact, alias, prefix, partial, typo);
        ResultActions secondPage = mvc.perform(request(NAME).param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(5));
        assertVillageOrder(secondPage, prefix, partial);
        mvc.perform(request(NAME).param("page", "2147483647").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(5))
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Naabali", "Nabli", "Nablai", "Nabalu", "Nabalix"})
    void acceptsOneInsertionDeletionSubstitutionOrAdjacentSwap(String query) throws Exception
    {
        UUID village = village(governorate, "قرية نابالي", NAME, PUBLISHED);
        search(query).andExpect(jsonPath(TOTAL).value(1))
                .andExpect(jsonPath(FIRST_ID).value(village.toString()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ncbsli", "Nablxi", "Nablax", "Nax", "Nabli Town", "%_"})
    void excludesDistantTyposShortTyposAndSymbolOnlySearches(String query) throws Exception
    {
        village(governorate, "قرية نابالي", NAME, PUBLISHED);
        search(query).andExpect(jsonPath(TOTAL).value(0));
    }

    @Test
    void searchesOnlyPublishedVillagesAndAppliesGovernorateBeforePagination() throws Exception
    {
        UUID local = village(governorate, "مارهان الأولى", "Marhan", PUBLISHED);
        UUID outside = village(otherGovernorate, "مارهان الثانية", "Marhan", PUBLISHED);
        UUID draft = village(governorate, "مارهان المسودة", "Private Draft", "DRAFT");
        UUID archived = village(governorate, "مارهان الأرشيف", "Private Archive", "ARCHIVED");
        alternative(draft, "Marhan", "EN", "ALTERNATIVE");
        alternative(archived, "Marhan", "EN", "HISTORICAL");

        List<UUID> rankedIds = List.of(local, outside).stream().sorted().toList();
        assertVillageOrder(search("Marhan").andExpect(jsonPath(TOTAL).value(2)),
                rankedIds.getFirst(), rankedIds.getLast());
        mvc.perform(request("Marhan").param("governorateId", governorate.toString()).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(1))
                .andExpect(jsonPath(FIRST_ID).value(local.toString()));
    }

    private MockHttpServletRequestBuilder request(String name)
    {
        return get(ENDPOINT).param("name", name);
    }

    private ResultActions search(String name) throws Exception
    {
        return mvc.perform(request(name)).andExpect(status().isOk());
    }

    private void assertVillageOrder(ResultActions response, UUID... expected) throws Exception
    {
        response.andExpect(jsonPath("$.numberOfElements").value(expected.length));
        for (int index = 0; index < expected.length; index++)
        {
            response.andExpect(jsonPath("$.content[%d].id", index).value(expected[index].toString()));
        }
    }

    private UUID village(UUID governorateId, String arabicName, String englishName, String state)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO villages (id, governorate_id, arabic_name, english_name, status)
                VALUES (?, ?, ?, ?, ?)
                """, id, governorateId, arabicName, englishName, state);
        return id;
    }

    private void alternative(UUID village, String name, String language, String type)
    {
        jdbc.update("INSERT INTO village_names (village_id, name, language, type) VALUES (?, ?, ?, ?)",
                village, name, language, type);
    }
}
