package ps.qaryati.api.revisor.dashboard.api;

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

import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class RevisorDashboardPostgresTest extends PostgresIntegrationTest
{
    private static final String ROUTE = "/api/v1/revisor/dashboard";

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtTokenService tokens;
    @Autowired StaffUserRepository staffUsers;
    private MockMvc mvc;

    @BeforeEach void setup()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test void countsOnlyActiveAssignedWorkWhileSharingTheSubmittedCorrectionQueue() throws Exception
    {
        UUID owner = staff(StaffRole.REVISOR), other = staff(StaffRole.REVISOR);
        UUID ownerRequest = activeRequest(owner);
        UUID otherRequest = activeRequest(other);
        addPendingCitation(ownerRequest);
        addPendingCitation(otherRequest);
        addOpenConflict(ownerRequest);
        addOpenConflict(otherRequest);
        addCorrection("SUBMITTED");
        addCorrection("REJECTED");

        mvc.perform(get(ROUTE).header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedReviewRequests").value(1))
                .andExpect(jsonPath("$.pendingCitationAssessments").value(1))
                .andExpect(jsonPath("$.unresolvedConflicts").value(1))
                .andExpect(jsonPath("$.pendingVisitorCorrections").value(1));

        mvc.perform(get(ROUTE).header("Authorization", bearer(staff(StaffRole.REVISOR))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedReviewRequests").value(0))
                .andExpect(jsonPath("$.pendingCitationAssessments").value(0))
                .andExpect(jsonPath("$.unresolvedConflicts").value(0))
                .andExpect(jsonPath("$.pendingVisitorCorrections").value(1));
    }

    private UUID staff(StaffRole role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,password_set,role) "
                        + "values (?,?, 'Revisor Dashboard',?,'unused',true,?)",
                id, id, id + "@example.test", role.name());
        return id;
    }

    private UUID activeRequest(UUID reviewer)
    {
        UUID governorate = jdbc.queryForObject("select id from governorates limit 1", UUID.class);
        UUID village = UUID.randomUUID(), request = UUID.randomUUID();
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) "
                + "values (?,?,'قرية','Dashboard village','PUBLISHED')", village, governorate);
        jdbc.update("insert into village_content_requests(id,village_id,type,status,current_review_cycle,title,submitted_at) "
                + "values (?,?,'UPDATE_VILLAGE','PENDING_REVIEW',1,'Dashboard request',now())", request, village);
        jdbc.update("insert into review_cycles(request_id,reviewer_id,cycle_number,status,submitted_at," +
                        "content_snapshot,source_snapshot,snapshot_hash) " +
                        "values (?,?,1,'IN_REVIEW',now(),'{}','{}','dashboard-hash')", request, reviewer);
        return request;
    }

    private UUID change(UUID request)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into content_changes(id,request_id,operation,target_type,target_record_id,field_name," +
                        "old_value,new_value,change_reason,conflict_key) " +
                        "values (?,?,'UPDATE','VILLAGE',?,'englishName','\"Old\"','\"New\"','Dashboard test',?)",
                id, request, UUID.randomUUID(), "dashboard-" + id);
        return id;
    }

    private void addPendingCitation(UUID request)
    {
        UUID source = UUID.randomUUID();
        jdbc.update("insert into sources(id,type,title,authority_type) values (?,'BOOK','Dashboard source','ACADEMIC')",
                source);
        jdbc.update("insert into source_citations(source_id,content_change_id,reference_note,evidence_status) " +
                "values (?,?,'Dashboard citation','PENDING')", source, change(request));
    }

    private void addOpenConflict(UUID request)
    {
        UUID conflict = UUID.randomUUID();
        UUID village = jdbc.queryForObject("select village_id from village_content_requests where id=?",
                UUID.class, request);
        jdbc.update("insert into conflict_cases(id,village_id,conflict_key,status) values (?,?,?,'POTENTIAL')",
                conflict, village, "dashboard-conflict-" + conflict);
        jdbc.update("insert into conflict_case_changes(conflict_case_id,content_change_id) values (?,?)",
                conflict, change(request));
    }

    private void addCorrection(String status)
    {
        UUID village = jdbc.queryForObject("select id from villages limit 1", UUID.class);
        jdbc.update("insert into visitor_suggestions(village_id,type,status,source_type,source_value,field_name," +
                        "proposed_value,reviewed_at,rejection_reason) values (?,'CORRECTION',?,'URL'," +
                        "'https://example.test/source','englishName','Proposed'," +
                        "case when ?='SUBMITTED' then null else now() end," +
                        "case when ?='REJECTED' then 'Not supported' else null end)",
                village, status, status, status);
    }

    private String bearer(UUID id)
    {
        return "Bearer " + tokens.generateAccessToken(staffUsers.findById(id).orElseThrow());
    }
}
