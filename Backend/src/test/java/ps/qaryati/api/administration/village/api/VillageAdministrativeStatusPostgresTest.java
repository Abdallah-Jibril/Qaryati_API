package ps.qaryati.api.administration.village.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.audit.infrastructure.AuditLogRepository;
import ps.qaryati.api.security.authentication.application.JwtTokenService;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class VillageAdministrativeStatusPostgresTest extends PostgresIntegrationTest
{
    private static final String ENDPOINT = "/api/v1/admin/villages/{villageId}/administrative-status";
    private static final String PUBLIC_CATALOG = "/api/v1/geography/villages";
    private static final String PUBLIC_DETAILS = PUBLIC_CATALOG + "/{id}";
    private static final String PUBLIC_TIMELINE = PUBLIC_DETAILS + "/timeline";
    private static final String FIRST_EVENT_TITLE = "$.events[0].title";
    private static final String CURRENT_STATUS = "$.currentStatus";
    private static final String ERROR_CODE = "$.errorCode";
    private static final String ARCHIVED = "ARCHIVED";
    private static final String PUBLISHED = "PUBLISHED";
    private static final String DRAFT = "DRAFT";
    private static final String ARCHIVE_BODY = "{\"status\":\"ARCHIVED\",\"reason\":\"  Duplicate village record  \"}";
    private static final String RESTORE_PUBLISHED = "{\"status\":\"PUBLISHED\",\"reason\":\"Archive was a mistake\"}";
    private static final String RESTORE_DRAFT = "{\"status\":\"DRAFT\",\"reason\":\"Research resumed\"}";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private StaffUserRepository staffUsers;
    @Autowired private JwtTokenService tokens;
    @MockitoSpyBean private AuditLogRepository auditLogs;

    private final List<UUID> testVillageIds = new ArrayList<>();
    private final List<UUID> testStaffIds = new ArrayList<>();
    private MockMvc mvc;
    private UUID governorateId;
    private UUID adminId;
    private String adminToken;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .addFilters(context.getBean(CorrelationIdFilter.class)).build();
        governorateId = jdbc.queryForObject("SELECT id FROM governorates ORDER BY code LIMIT 1", UUID.class);
        adminId = createStaff(StaffRole.ADMIN);
        adminToken = bearerToken(adminId);
    }

    @AfterEach
    void removeTestRecords()
    {
        for (UUID id : testVillageIds)
        {
            jdbc.update("DELETE FROM audit_logs WHERE village_id = ?", id);
            jdbc.update("DELETE FROM villages WHERE id = ?", id);
        }
        for (UUID id : testStaffIds)
        {
            jdbc.update("DELETE FROM staff_users WHERE id = ?", id);
        }
    }

    @Test
    void hidesAndRestoresTheSamePublishedVillageInThePublicCatalog() throws Exception
    {
        UUID id = createVillage(PUBLISHED);
        String originalTitle = "School opening";
        String correctedTitle = "Opening of the first school";
        String correctedOverview = "Updated village history";
        jdbc.update("""
                INSERT INTO historical_events (village_id, title, description, start_year, date_precision)
                VALUES (?, ?, 'Local school opened', 1930, 'EXACT_YEAR')
                """, id, originalTitle);
        mvc.perform(get(PUBLIC_DETAILS, id)).andExpect(status().isOk());
        mvc.perform(get(PUBLIC_TIMELINE, id)).andExpect(status().isOk())
                .andExpect(jsonPath(FIRST_EVENT_TITLE).value(originalTitle));

        update(id, ARCHIVE_BODY).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.villageId").value(id.toString()))
                .andExpect(jsonPath("$.previousStatus").value(PUBLISHED))
                .andExpect(jsonPath(CURRENT_STATUS).value(ARCHIVED))
                .andExpect(jsonPath("$._links.self.method").value("PATCH"))
                .andExpect(jsonPath("$._links.publicVillage").doesNotExist());

        mvc.perform(get(PUBLIC_DETAILS, id)).andExpect(status().isNotFound());
        mvc.perform(get(PUBLIC_TIMELINE, id)).andExpect(status().isNotFound());
        mvc.perform(get(PUBLIC_CATALOG).param("name", villageName(id)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty());

        jdbc.update("UPDATE villages SET historical_overview = ? WHERE id = ?", correctedOverview, id);
        jdbc.update("UPDATE historical_events SET title = ? WHERE village_id = ?", correctedTitle, id);
        update(id, RESTORE_PUBLISHED).andExpect(status().isOk())
                .andExpect(jsonPath("$.previousStatus").value(ARCHIVED))
                .andExpect(jsonPath(CURRENT_STATUS).value(PUBLISHED))
                .andExpect(jsonPath("$._links.publicVillage.href").value(PUBLIC_CATALOG + "/" + id));
        mvc.perform(get(PUBLIC_DETAILS, id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.englishName").value(villageName(id)))
                .andExpect(jsonPath("$.historicalOverview").value(correctedOverview));
        mvc.perform(get(PUBLIC_TIMELINE, id)).andExpect(status().isOk())
                .andExpect(jsonPath(FIRST_EVENT_TITLE).value(correctedTitle));
        mvc.perform(get(PUBLIC_CATALOG).param("name", villageName(id)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(id.toString()));

        assertEquals(2, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs WHERE village_id = ? AND entity_id = ? AND actor_user_id = ?
                  AND actor_role = 'ADMIN' AND entity_type = 'VILLAGE'
                  AND ((action = 'VILLAGE_ARCHIVED' AND before_data ->> 'status' = 'PUBLISHED'
                        AND after_data ->> 'status' = 'ARCHIVED' AND after_data ->> 'reason' = 'Duplicate village record')
                    OR (action = 'VILLAGE_RESTORED' AND before_data ->> 'status' = 'ARCHIVED'
                        AND after_data ->> 'status' = 'PUBLISHED' AND after_data ->> 'reason' = 'Archive was a mistake'))
                """, Integer.class, id, id, adminId));
    }

    @Test
    void restoresAnArchivedDraftToDraftOnly() throws Exception
    {
        UUID id = createVillage(DRAFT);
        update(id, ARCHIVE_BODY).andExpect(status().isOk());
        update(id, RESTORE_PUBLISHED).andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VIL-002"));
        update(id, RESTORE_DRAFT).andExpect(status().isOk())
                .andExpect(jsonPath(CURRENT_STATUS).value(DRAFT))
                .andExpect(jsonPath("$._links.publicVillage").doesNotExist());
        mvc.perform(get(PUBLIC_DETAILS, id)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING_REVIEW", "ARCHIVED"})
    void rejectsArchivingFromAnIneligibleStatus(String current) throws Exception
    {
        UUID id = createVillage(current);
        update(id, ARCHIVE_BODY).andExpect(status().isConflict());
        assertEquals(current, currentStatus(id));
    }

    @Test
    void rejectsDirectPublishingAndRestorationWithoutHistory() throws Exception
    {
        update(createVillage(DRAFT), RESTORE_PUBLISHED).andExpect(status().isConflict());
        UUID archived = createVillage(ARCHIVED);
        update(archived, RESTORE_PUBLISHED).andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VIL-003"));
        assertEquals(ARCHIVED, currentStatus(archived));
    }

    @Test
    void recordsOneArchiveWhenTwoRequestsArriveTogether() throws Exception
    {
        UUID id = createVillage(PUBLISHED);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> archive = () ->
        {
            start.await();
            return update(id, ARCHIVE_BODY).andReturn().getResponse().getStatus();
        };
        try (var executor = Executors.newFixedThreadPool(2))
        {
            var first = executor.submit(archive);
            var second = executor.submit(archive);
            start.countDown();
            assertEquals(List.of(200, 409), IntStream.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS))
                    .sorted().boxed().toList());
        }
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE village_id = ? AND action = 'VILLAGE_ARCHIVED'",
                Integer.class, id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\":\"PENDING_REVIEW\",\"reason\":\"Awaiting review\"}",
            "{\"status\":\"ARCHIVED\"}", "{\"status\":\"ARCHIVED\",\"reason\":\"  \"}"})
    void rejectsInvalidStatusAndReason(String body) throws Exception
    {
        update(UUID.randomUUID(), body).andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VAL-001"));
    }

    @Test
    void rejectsMissingInvalidAndUnsupportedRequests() throws Exception
    {
        UUID id = UUID.randomUUID();
        update(id, ARCHIVE_BODY).andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VIL-001"));
        mvc.perform(patch(ENDPOINT, "invalid-uuid").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(ARCHIVE_BODY))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(ENDPOINT, id).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.TEXT_PLAIN).content(ARCHIVE_BODY))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void restrictsTheEndpointToAdministrators() throws Exception
    {
        UUID id = UUID.randomUUID();
        mvc.perform(patch(ENDPOINT, id).contentType(MediaType.APPLICATION_JSON).content(ARCHIVE_BODY))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(ENDPOINT, id).header(HttpHeaders.AUTHORIZATION, bearerToken(createStaff(StaffRole.EDITOR)))
                        .contentType(MediaType.APPLICATION_JSON).content(ARCHIVE_BODY))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @CsvSource({"500, QRY-SYS-001", "503, QRY-SVC-001"})
    void rollsBackTheStatusChangeIfTheAuditWriteFails(int responseStatus, String errorCode) throws Exception
    {
        UUID id = createVillage(PUBLISHED);
        RuntimeException failure = responseStatus == 503
                ? new DataAccessResourceFailureException("Test resource unavailable")
                : new IllegalStateException("Test audit write failure");
        doThrow(failure).when(auditLogs).insert(any());

        update(id, ARCHIVE_BODY).andExpect(status().is(responseStatus))
                .andExpect(jsonPath(ERROR_CODE).value(errorCode));
        assertEquals(PUBLISHED, currentStatus(id));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE village_id = ?", Integer.class, id));
    }

    private ResultActions update(UUID id, String body) throws Exception
    {
        return mvc.perform(patch(ENDPOINT, id).header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String currentStatus(UUID id)
    {
        return jdbc.queryForObject("SELECT status FROM villages WHERE id = ?", String.class, id);
    }

    private UUID createVillage(String status)
    {
        UUID id = UUID.randomUUID();
        testVillageIds.add(id);
        jdbc.update("INSERT INTO villages(id, governorate_id, arabic_name, english_name, status) VALUES (?, ?, ?, ?, ?)",
                id, governorateId, "قرية تجريبية", villageName(id), status);
        return id;
    }

    private String villageName(UUID id)
    {
        return "Village " + id;
    }

    private UUID createStaff(StaffRole role)
    {
        UUID id = UUID.randomUUID();
        testStaffIds.add(id);
        jdbc.update("""
                INSERT INTO staff_users(id, created_by_admin_id, full_name, email, password_hash, password_set, role)
                VALUES (?, ?, 'Village Status Test User', ?, 'unused-hash', true, ?)
                """, id, id, id + "@example.test", role.name());
        return id;
    }

    private String bearerToken(UUID id)
    {
        return "Bearer " + tokens.generateAccessToken(staffUsers.findById(id).orElseThrow());
    }
}
