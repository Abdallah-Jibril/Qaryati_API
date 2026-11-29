package ps.qaryati.api.editorial.dashboard.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.security.authentication.application.JwtTokenService;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class EditorDashboardPostgresTest extends PostgresIntegrationTest
{
    private static final String DASHBOARD_PATH = "/api/v1/editor/dashboard";
    private static final String UPDATE_VILLAGE = "UPDATE_VILLAGE";
    private static final String DRAFT = "DRAFT";
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtTokenService tokens;
    @Autowired StaffUserRepository staffUsers;
    @Autowired ObjectMapper json;
    private MockMvc mvc;

    @BeforeEach void setup()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test void countsOnlyAssignedEditorsRequestsAndLinksToExistingDraftList() throws Exception
    {
        UUID owner = staff(StaffRole.EDITOR), other = staff(StaffRole.EDITOR);
        request(owner, UPDATE_VILLAGE, DRAFT);
        request(owner, "NEW_VILLAGE", DRAFT);
        request(owner, UPDATE_VILLAGE, "PENDING_REVIEW");
        request(owner, UPDATE_VILLAGE, "REJECTED");
        request(owner, UPDATE_VILLAGE, "APPROVED");
        request(other, UPDATE_VILLAGE, DRAFT);
        request(other, UPDATE_VILLAGE, "PENDING_REVIEW");

        var body = json.readTree(mvc.perform(get(DASHBOARD_PATH)
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse().getContentAsString());
        for (String field : new String[] {"drafts", "newVillageAssignments", "pendingSubmissions", "rejectedSubmissions", "approvedSubmissions"})
            assertEquals(1, body.required(field).asInt(), field);
        assertEquals(DASHBOARD_PATH, body.required("_links").required("self").required("href").asText());
        assertEquals("/api/v1/editor/drafts", body.required("_links").required("updateDrafts").required("href").asText());
        mvc.perform(get("/api/v1/editor/drafts").header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test void deniesAnonymousAndOtherStaffRoles() throws Exception
    {
        mvc.perform(get(DASHBOARD_PATH)).andExpect(status().isUnauthorized());
        mvc.perform(get(DASHBOARD_PATH).header("Authorization", bearer(staff(StaffRole.ADMIN))))
                .andExpect(status().isForbidden());
        mvc.perform(get(DASHBOARD_PATH).header("Authorization", bearer(staff(StaffRole.REVISOR))))
                .andExpect(status().isForbidden());
    }

    private UUID staff(StaffRole role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,password_set,role) values (?,?, 'Dashboard User',?,'unused',true,?)",
                id, id, id + "@example.test", role.name());
        return id;
    }

    private void request(UUID editor, String type, String status)
    {
        UUID governorate = jdbc.queryForObject("select id from governorates limit 1", UUID.class);
        UUID village = UUID.randomUUID();
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) values (?,?,'Dashboard village','Dashboard village',?)",
                village, governorate, "NEW_VILLAGE".equals(type) ? DRAFT : "PUBLISHED");
        jdbc.update("""
                insert into village_content_requests(village_id,created_by_staff_id,assigned_editor_id,type,status,title,
                    submitted_at,approved_at)
                values (?,?,?,?,?,'Dashboard request',
                    case when ? in ('PENDING_REVIEW','REJECTED','APPROVED') then CURRENT_TIMESTAMP end,
                    case when ? = 'APPROVED' then CURRENT_TIMESTAMP end)
                """, village, editor, editor, type, status, status, status);
    }

    private String bearer(UUID id)
    {
        return "Bearer " + tokens.generateAccessToken(staffUsers.findById(id).orElseThrow());
    }
}
