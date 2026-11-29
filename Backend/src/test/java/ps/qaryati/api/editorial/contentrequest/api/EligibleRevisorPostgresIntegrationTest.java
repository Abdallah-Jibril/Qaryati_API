package ps.qaryati.api.editorial.contentrequest.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class EligibleRevisorPostgresIntegrationTest extends PostgresIntegrationTest
{
    @Autowired JdbcTemplate jdbc;
    @Autowired WebApplicationContext context;

    @Test @Transactional void listsOnlyActiveUnlockedRevisorsWithoutPrivateFields() throws Exception
    {
        UUID active = staff("REVISOR", "ACTIVE", false);
        staff("REVISOR", "SUSPENDED", false);
        staff("REVISOR", "ACTIVE", true);
        staff("EDITOR", "ACTIVE", false);
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var editor = jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", "EDITOR"))
                .authorities(new SimpleGrantedAuthority("ROLE_EDITOR"));
        mvc.perform(get("/api/v1/editor/revisors").with(editor))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.content[?(@.id=='" + active + "')].fullName").exists())
                .andExpect(jsonPath("$._links.self.method").value("GET"))
                .andExpect(jsonPath("$.content[0].email").doesNotExist());
        mvc.perform(get("/api/v1/editor/revisors")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/editor/revisors").with(jwt().jwt(token ->
                        token.subject(UUID.randomUUID().toString()).claim("role", "REVISOR"))
                        .authorities(new SimpleGrantedAuthority("ROLE_REVISOR"))))
                .andExpect(status().isForbidden());
        assertEquals(1L, jdbc.queryForObject("select count(*) from staff_users where id=? and role='REVISOR'", Long.class, active));
    }

    private UUID staff(String role, String status, boolean locked)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,role,account_status,account_locked,locked_at) "
                + "values (?,?,'Test Revisor',?,'unused',?,?,?,case when ? then current_timestamp else null end)",
                id, id, id + "@example.test", role, status, locked, locked);
        return id;
    }
}
