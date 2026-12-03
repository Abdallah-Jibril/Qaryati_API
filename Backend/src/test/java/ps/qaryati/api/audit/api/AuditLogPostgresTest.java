package ps.qaryati.api.audit.api;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.security.authentication.application.JwtTokenService;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class AuditLogPostgresTest extends PostgresIntegrationTest
{
    private static final String ENDPOINT = "/api/v1/audit-logs";
    private static final String EXPORT = ENDPOINT + "/export";
    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final int ENTRY_ID_COLUMN = 9;
    private static final String ARCHIVED = "VILLAGE_ARCHIVED";
    private static final String RESTORED = "VILLAGE_RESTORED";
    private static final String FROM = "2026-01-12T10:00:00Z";
    private static final String TO = "2026-01-12T12:00:00Z";
    private static final String FIRST_ID = "$.content[0].id";
    private static final String TOTAL = "$.totalElements";
    private static final String ERROR_CODE = "$.errorCode";
    private static final String ACTOR_ID = "actorId";
    private static final String NEXT = "$._links.next.href";
    private static final String PREVIOUS = "$._links.prev.href";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private StaffUserRepository staffUsers;
    @Autowired private JwtTokenService tokens;

    private MockMvc mvc;
    private UUID village;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .addFilters(context.getBean(CorrelationIdFilter.class))
                .build();
        village = jdbc.queryForObject("SELECT id FROM villages ORDER BY id LIMIT 1", UUID.class);
    }

    @Test
    void filtersAndPaginatesAdminResultsInNewestFirstOrder() throws Exception
    {
        UUID admin = createStaff(StaffRole.ADMIN);
        UUID actor = createStaff(StaffRole.EDITOR);
        UUID older = insertEntry(actor, StaffRole.EDITOR, village, ARCHIVED, FROM);
        UUID newer = insertEntry(actor, StaffRole.EDITOR, village, ARCHIVED, TO);
        insertEntry(actor, StaffRole.EDITOR, village, RESTORED, TO);
        insertEntry(actor, StaffRole.EDITOR, null, ARCHIVED, TO);
        insertEntry(actor, StaffRole.REVISOR, village, ARCHIVED, TO);
        insertEntry(admin, StaffRole.EDITOR, village, ARCHIVED, TO);
        insertEntry(actor, StaffRole.EDITOR, village, ARCHIVED, "2026-01-12T09:59:59Z");
        insertEntry(actor, StaffRole.EDITOR, village, ARCHIVED, "2026-01-12T12:00:01Z");

        String filterUrl = ENDPOINT + "?action=" + ARCHIVED + "&villageId=" + village + "&from=" + FROM
                + "&to=" + TO + "&actorId=" + actor + "&role=EDITOR&page=";
        String firstPage = filterUrl + "0&size=1";
        String secondPage = filterUrl + "1&size=1";
        String token = bearerToken(admin);
        mvc.perform(authenticated(firstPage, token))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath(TOTAL).value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath(FIRST_ID).value(newer.toString()))
                .andExpect(jsonPath("$.content[0].resourceType").value("VILLAGE"))
                .andExpect(jsonPath("$.content[0].resourceId").value(village.toString()))
                .andExpect(jsonPath("$.content[0].beforeData").doesNotExist())
                .andExpect(jsonPath("$.content[0].afterData").doesNotExist())
                .andExpect(jsonPath("$.content[0].metadata").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").value(firstPage))
                .andExpect(jsonPath("$._links.next.method").value("GET"))
                .andExpect(jsonPath(NEXT).value(secondPage))
                .andExpect(jsonPath(PREVIOUS).doesNotExist());

        mvc.perform(authenticated(secondPage, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(2))
                .andExpect(jsonPath(FIRST_ID).value(older.toString()))
                .andExpect(jsonPath(PREVIOUS).value(firstPage))
                .andExpect(jsonPath(NEXT).doesNotExist());
    }

    @Test
    void showsActorlessEntriesToAdminsAndReturnsAnEmptyPageWhenNothingMatches() throws Exception
    {
        String token = bearerToken(createStaff(StaffRole.ADMIN));
        UUID systemEntry = insertEntry(null, null, village, ARCHIVED, FROM);
        String exactDate = ENDPOINT + "?from=" + FROM + "&to=" + FROM;

        mvc.perform(authenticated(exactDate, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath(FIRST_ID).value(systemEntry.toString()))
                .andExpect(jsonPath("$.content[0].actorType").value("SYSTEM"))
                .andExpect(jsonPath("$.content[0].actorId").doesNotExist())
                .andExpect(jsonPath("$.content[0].actorRole").doesNotExist());

        mvc.perform(authenticated(exactDate + "&action=" + RESTORED, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(0))
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = StaffRole.class, names = {"EDITOR", "REVISOR"})
    void restrictsStaffResultsAndPaginationTotalsToTheirOwnEntries(StaffRole role) throws Exception
    {
        UUID caller = createStaff(role);
        UUID other = createStaff(role);
        UUID ownEntry = insertEntry(caller, role, village, ARCHIVED, FROM);
        insertEntry(other, role, village, ARCHIVED, TO);
        insertEntry(null, null, village, ARCHIVED, TO);
        String token = bearerToken(caller);

        mvc.perform(authenticated(ENDPOINT + "?size=1", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(1))
                .andExpect(jsonPath(FIRST_ID).value(ownEntry.toString()))
                .andExpect(jsonPath(NEXT).doesNotExist());

        mvc.perform(get(ENDPOINT).param(ACTOR_ID, caller.toString()).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(1));

        mvc.perform(get(ENDPOINT).param(ACTOR_ID, other.toString()).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-005"));

        mvc.perform(get(ENDPOINT).param("role", role.name()).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-005"));
    }

    @Test
    void requiresBearerAuthentication() throws Exception
    {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-004"));
    }

    @ParameterizedTest
    @CsvSource({"page,-1", "size,101", "action,invalid", "actorId,wrong", "role,INVALID", "from,invalid"})
    void rejectsInvalidFilters(String filter, String value) throws Exception
    {
        mvc.perform(get(ENDPOINT).param(filter, value)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(createStaff(StaffRole.ADMIN))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VAL-001"));
    }

    @Test
    void rejectsAReversedDateRange() throws Exception
    {
        String token = bearerToken(createStaff(StaffRole.ADMIN));
        mvc.perform(authenticated(ENDPOINT + "?from=" + TO + "&to=" + FROM, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VAL-001"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("dateRangeValid"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("AssertTrue"));
    }

    @Test
    void exportsAllMatchingPagesAsAnExcelWorkbookWithTheLatestEntryFirst() throws Exception
    {
        UUID admin = createStaff(StaffRole.ADMIN);
        UUID older = insertEntry(admin, StaffRole.ADMIN, village, ARCHIVED, FROM);
        UUID newer = insertEntry(admin, StaffRole.ADMIN, village, ARCHIVED, TO);
        insertEntry(admin, StaffRole.ADMIN, village, ARCHIVED, "2026-01-12T09:59:59Z");
        insertEntry(admin, StaffRole.ADMIN, village, RESTORED, TO);
        String token = bearerToken(admin);
        String filters = "action=" + ARCHIVED + "&villageId=" + village + "&from=" + FROM + "&actorId=" + admin;
        String exportHref = EXPORT + "?format=xlsx&" + filters;

        mvc.perform(authenticated(ENDPOINT + "?" + filters + "&page=0&size=1", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(2))
                .andExpect(jsonPath("$._links.export.href").value(exportHref))
                .andExpect(jsonPath("$._links.export.method").value("GET"));

        var file = mvc.perform(authenticated(exportHref, token))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(XLSX))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"qaryati-audit-logs.xlsx\""))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().string(HttpHeaders.LINK,
                        "<" + ENDPOINT + "?" + filters + ">; rel=\"alternate\"; type=\"application/json\""))
                .andReturn().getResponse();
        try (var workbook = openWorkbook(file.getContentAsByteArray()))
        {
            var sheet = workbook.getSheetAt(0);
            assertEquals(3, sheet.getPhysicalNumberOfRows());
            assertEquals(newer.toString(), sheet.getRow(1).getCell(ENTRY_ID_COLUMN).getStringCellValue());
            assertEquals(older.toString(), sheet.getRow(2).getCell(ENTRY_ID_COLUMN).getStringCellValue());
        }
    }

    @ParameterizedTest
    @EnumSource(value = StaffRole.class, names = {"EDITOR", "REVISOR"})
    void exportsOnlyTheStaffMembersOwnEntries(StaffRole role) throws Exception
    {
        UUID caller = createStaff(role);
        UUID other = createStaff(role);
        UUID own = insertEntry(caller, role, village, ARCHIVED, FROM);
        insertEntry(other, role, village, ARCHIVED, TO);
        String token = bearerToken(caller);

        byte[] file = mvc.perform(get(EXPORT).accept(XLSX).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (var workbook = openWorkbook(file))
        {
            var sheet = workbook.getSheetAt(0);
            assertEquals(2, sheet.getPhysicalNumberOfRows());
            assertEquals(own.toString(), sheet.getRow(1).getCell(ENTRY_ID_COLUMN).getStringCellValue());
        }

        mvc.perform(get(EXPORT).accept(XLSX).param(ACTOR_ID, other.toString()).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-005"));
    }

    @Test
    void editorFiltersOwnEntriesAndExportsTheSameSelection() throws Exception
    {
        UUID editor = createStaff(StaffRole.EDITOR);
        UUID other = createStaff(StaffRole.EDITOR);
        UUID matching = insertEntry(editor, StaffRole.EDITOR, village, ARCHIVED, FROM);
        insertEntry(editor, StaffRole.EDITOR, village, RESTORED, FROM);
        insertEntry(editor, StaffRole.EDITOR, null, ARCHIVED, FROM);
        insertEntry(other, StaffRole.EDITOR, village, ARCHIVED, FROM);
        String filters = "action=" + ARCHIVED + "&villageId=" + village + "&from=" + FROM + "&to=" + TO;
        String token = bearerToken(editor);

        mvc.perform(authenticated(ENDPOINT + "?" + filters + "&page=0&size=1", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(1))
                .andExpect(jsonPath(FIRST_ID).value(matching.toString()))
                .andExpect(jsonPath("$._links.export.href").value(EXPORT + "?format=xlsx&" + filters))
                .andExpect(jsonPath(NEXT).doesNotExist());

        byte[] file = mvc.perform(authenticated(EXPORT + "?format=xlsx&" + filters, token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (var workbook = openWorkbook(file))
        {
            assertEquals(2, workbook.getSheetAt(0).getPhysicalNumberOfRows());
            assertEquals(matching.toString(), workbook.getSheetAt(0).getRow(1)
                    .getCell(ENTRY_ID_COLUMN).getStringCellValue());
        }
    }

    @Test
    void exportsColumnHeadersForAnEmptySelection() throws Exception
    {
        String token = bearerToken(createStaff(StaffRole.ADMIN));
        byte[] file = mvc.perform(get(EXPORT).param(ACTOR_ID, UUID.randomUUID().toString())
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (var workbook = openWorkbook(file))
        {
            var sheet = workbook.getSheetAt(0);
            assertEquals(1, sheet.getPhysicalNumberOfRows());
            assertEquals("Occurred At (UTC)", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals(10, sheet.getRow(0).getPhysicalNumberOfCells());
        }
    }

    @Test
    void returnsJsonForInvalidOrUnauthenticatedExportRequests() throws Exception
    {
        mvc.perform(get(EXPORT).accept(XLSX))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));

        String token = bearerToken(createStaff(StaffRole.ADMIN));
        mvc.perform(get(EXPORT).accept(XLSX).param("format", "csv").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("format"));

        mvc.perform(get(EXPORT).accept(XLSX).param("from", TO).param("to", FROM).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("dateRangeValid"));
    }

    @Test
    void rejectsAnOversizedExportAndKeepsListNavigationWithinItsPageLimit() throws Exception
    {
        UUID admin = createStaff(StaffRole.ADMIN);
        jdbc.update("""
                INSERT INTO audit_logs(actor_user_id, actor_type, actor_role, action, outcome, entity_type, correlation_id)
                SELECT ?, 'STAFF_USER', 'ADMIN', 'VILLAGE_ARCHIVED', 'SUCCESS', 'VILLAGE', 'audit-bulk-test'
                FROM generate_series(1, 10000)
                """, admin);
        String token = bearerToken(admin);

        byte[] file = mvc.perform(get(EXPORT).accept(XLSX).param(ACTOR_ID, admin.toString())
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (var workbook = openWorkbook(file))
        {
            assertEquals(10001, workbook.getSheetAt(0).getPhysicalNumberOfRows());
        }

        insertEntry(admin, StaffRole.ADMIN, village, ARCHIVED, TO);
        mvc.perform(get(EXPORT).accept(XLSX).param(ACTOR_ID, admin.toString()).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().is(413))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUD-001"));

        insertEntry(admin, StaffRole.ADMIN, village, ARCHIVED, TO);
        mvc.perform(get(ENDPOINT).param(ACTOR_ID, admin.toString()).param("size", "1").param("page", "10000")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath(TOTAL).value(10002))
                .andExpect(jsonPath(NEXT).doesNotExist());
    }

    private XSSFWorkbook openWorkbook(byte[] bytes) throws IOException
    {
        return new XSSFWorkbook(new ByteArrayInputStream(bytes));
    }

    private RequestBuilder authenticated(String path, String token)
    {
        return get(URI.create(path)).header(HttpHeaders.AUTHORIZATION, token);
    }

    private UUID insertEntry(UUID actor, StaffRole role, UUID villageId, String action, String timestamp)
    {
        return jdbc.queryForObject("""
                INSERT INTO audit_logs(occurred_at, actor_user_id, actor_type, actor_role, village_id,
                                       action, outcome, entity_type, entity_id, before_data, after_data,
                                       metadata, correlation_id)
                VALUES (CAST(? AS timestamptz), ?, ?, ?, ?, ?, 'SUCCESS', 'VILLAGE', ?,
                        '{"internal":"previous"}', '{"internal":"next"}', '{"internal":"metadata"}', 'audit-test')
                RETURNING id
                """, UUID.class, timestamp, actor, actor == null ? "SYSTEM" : "STAFF_USER",
                role == null ? null : role.name(), villageId, action, villageId);
    }

    private UUID createStaff(StaffRole role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO staff_users(id, created_by_admin_id, full_name, email, password_hash, password_set, role)
                VALUES (?, ?, 'Audit Test User', ?, 'unused-hash', true, ?)
                """, id, id, id + "@example.test", role.name());
        return id;
    }

    private String bearerToken(UUID id)
    {
        return "Bearer " + tokens.generateAccessToken(staffUsers.findById(id).orElseThrow());
    }
}
