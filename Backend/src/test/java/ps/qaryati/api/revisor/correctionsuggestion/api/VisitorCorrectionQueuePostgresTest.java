package ps.qaryati.api.revisor.correctionsuggestion.api;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class VisitorCorrectionQueuePostgresTest extends PostgresIntegrationTest
{
    private static final String QUEUE = "/api/v1/revisor/visitor-correction-suggestions";
    private static final String SUBMISSIONS = "/api/v1/contribution/visitor-suggestions";
    private static final String SOURCE = "https://example.org/village-reference";
    private static final String ITEM = "$.content[0]";
    private static final String REVISOR = "REVISOR";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entities;
    @Autowired private ObjectMapper json;

    private MockMvc mvc;
    private UUID village;
    private UUID governorate;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        governorate = jdbc.queryForObject("select id from governorates order by code limit 1", UUID.class);
        village = UUID.randomUUID();
        jdbc.update("""
                insert into villages (id, governorate_id, arabic_name, english_name, status, elevation_meters)
                values (?, ?, 'قرية للاختبار', 'Test village', 'PUBLISHED', 320.25)
                """, village, governorate);
    }

    @Test
    void listsCorrectionsFromVisitorSubmissionsWithStablePaginationAndCurrentValues() throws Exception
    {
        var older = submitCorrection("elevationMeters", "325.50");
        var newer = submitCorrection("englishName", "Updated village");
        jdbc.update("update visitor_suggestions set submitted_at = now() - interval '1 day' where id = ?", older);
        entities.clear();
        mvc.perform(post(SUBMISSIONS + "/new-village").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("governorateId", governorate,
                                "suggestedArabicName", "قرية مقترحة", "suggestedEnglishName", "Suggested village",
                                "sourceType", "URL", "sourceValue", SOURCE))))
                .andExpect(status().isCreated());

        mvc.perform(get(QUEUE).with(staff(REVISOR)).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath(ITEM + ".suggestionId").value(newer.toString()))
                .andExpect(jsonPath(ITEM + ".fieldName").value("englishName"))
                .andExpect(jsonPath(ITEM + ".currentValue").value("Test village"))
                .andExpect(jsonPath(ITEM + ".proposedValue").value("Updated village"))
                .andExpect(jsonPath(ITEM + ".sourceValue").value(SOURCE))
                .andExpect(jsonPath(ITEM + "._links.village.href").value("/api/v1/geography/villages/" + village))
                .andExpect(jsonPath("$._links.next.href").value(QUEUE + "?status=SUBMITTED&page=1&size=1"));

        mvc.perform(get(QUEUE).with(staff(REVISOR)).param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(ITEM + ".suggestionId").value(older.toString()))
                .andExpect(jsonPath(ITEM + ".currentValue").value("320.25"))
                .andExpect(jsonPath(ITEM + ".proposedValue").value("325.50"))
                .andExpect(jsonPath("$._links.prev.href").value(QUEUE + "?status=SUBMITTED&page=0&size=1"));
    }

    @Test
    void returnsReviewedCorrectionsAndOmitsPublicLinksForArchivedVillages() throws Exception
    {
        var id = submitCorrection("nameOrigin", "Suggested name origin");
        jdbc.update("update villages set status = 'ARCHIVED' where id = ?", village);
        jdbc.update("""
                update visitor_suggestions set status = 'REJECTED', reviewed_at = now(),
                rejection_reason = 'Source does not support the correction.' where id = ?
                """, id);
        entities.clear();

        mvc.perform(get(QUEUE).with(staff(REVISOR)).param("status", "REJECTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(ITEM + ".suggestionId").value(id.toString()))
                .andExpect(jsonPath(ITEM + ".villageStatus").value("ARCHIVED"))
                .andExpect(jsonPath(ITEM + ".currentValue").doesNotExist())
                .andExpect(jsonPath(ITEM + ".reviewedAt").isString())
                .andExpect(jsonPath(ITEM + ".rejectionReason").value("Source does not support the correction."))
                .andExpect(jsonPath(ITEM + "._links.village").doesNotExist());
        mvc.perform(get(QUEUE).with(staff(REVISOR)).param("status", "ACCEPTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @ParameterizedTest
    @CsvSource({"status, UNKNOWN", "page, -1", "page, 10001", "page, invalid", "size, 0", "size, 101"})
    void validatesStatusAndPageBounds(String parameter, String value) throws Exception
    {
        mvc.perform(get(QUEUE).with(staff(REVISOR)).param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
    }

    @Test
    void requiresTheRevisorRole() throws Exception
    {
        mvc.perform(get(QUEUE)).andExpect(status().isUnauthorized());
        mvc.perform(get(QUEUE).with(staff("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(get(QUEUE).with(staff("EDITOR"))).andExpect(status().isForbidden());
    }

    private UUID submitCorrection(String field, String proposed) throws Exception
    {
        var input = Map.of("villageId", village, "fieldName", field, "proposedValue", proposed,
                "sourceType", "URL", "sourceValue", SOURCE);
        var response = mvc.perform(post(SUBMISSIONS + "/correction").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(input)))
                .andExpect(status().isCreated()).andReturn().getResponse();
        var body = json.readTree(response.getContentAsString());
        return UUID.fromString(body.get("id").asString());
    }

    private static JwtRequestPostProcessor staff(String role)
    {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
