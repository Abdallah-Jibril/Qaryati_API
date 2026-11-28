package ps.qaryati.api.administration.staffuser.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserPageResponse;
import ps.qaryati.api.administration.staffuser.api.dto.CreateStaffUserRequest;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserCreatedResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserSearchRequest;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserSummaryResponse;
import ps.qaryati.api.administration.staffuser.application.StaffAccountStatusService;
import ps.qaryati.api.administration.staffuser.application.StaffUserCommandService;
import ps.qaryati.api.administration.staffuser.application.StaffUserProfileService;
import ps.qaryati.api.administration.staffuser.application.StaffUserQueryService;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StaffUserControllerTest
{
    private static final String ENDPOINT = "/api/v1/admin/users";

    private StaffUserQueryService staffUserQueryService;
    private MockMvc mockMvc;

    private StaffUserController controller(StaffUserCommandService commands)
    {
        return new StaffUserController(
                staffUserQueryService,
                commands,
                mock(StaffAccountStatusService.class),
                mock(StaffUserProfileService.class)
        );
    }

    @BeforeEach
    void setUp()
    {
        staffUserQueryService = mock(StaffUserQueryService.class);
        StaffUserCommandService commandService = mock(StaffUserCommandService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders
                .standaloneSetup(controller(commandService))
                .setValidator(validator)
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new CorrelationIdFilter())
                .build();
    }

    @Test
    void shouldReturnPagedStaffUserSummariesAndBindFilters() throws Exception
    {
        UUID id = UUID.randomUUID();
        StaffUserPageResponse response = new StaffUserPageResponse(
                List.of(new StaffUserSummaryResponse(
                        id,
                        "Ahmad Khalil",
                        StaffRole.EDITOR,
                        AccountStatus.ACTIVE
                )),
                1,
                2,
                5,
                3
        );
        when(staffUserQueryService.searchStaffUsers(any(StaffUserSearchRequest.class)))
                .thenReturn(response);

        mockMvc.perform(get(ENDPOINT)
                        .param("search", "ahmad")
                        .param("role", "EDITOR")
                        .param("status", "ACTIVE")
                        .param("page", "1")
                        .param("size", "2")
                        .header(CorrelationIdFilter.HEADER_NAME, "admin-list-test"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string(
                        CorrelationIdFilter.HEADER_NAME,
                        "admin-list-test"
                ))
                .andExpect(jsonPath("$.content[0].id").value(id.toString()))
                .andExpect(jsonPath("$.content[0]._links.self.href").value(ENDPOINT + "/" + id))
                .andExpect(jsonPath("$._links.self.href").value(ENDPOINT + "?page=1&size=2&role=EDITOR&status=ACTIVE&search=ahmad"))
                .andExpect(jsonPath("$._links.prev.href").value(ENDPOINT + "?page=0&size=2&role=EDITOR&status=ACTIVE&search=ahmad"))
                .andExpect(jsonPath("$._links.next.href").value(ENDPOINT + "?page=2&size=2&role=EDITOR&status=ACTIVE&search=ahmad"))
                .andExpect(jsonPath("$.content[0].fullName").value("Ahmad Khalil"))
                .andExpect(jsonPath("$.content[0].role").value("EDITOR"))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[0].email").doesNotExist())
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$.content[0].failedLoginAttempts").doesNotExist())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));

        verify(staffUserQueryService).searchStaffUsers(
                new StaffUserSearchRequest(
                        "ahmad",
                        StaffRole.EDITOR,
                        AccountStatus.ACTIVE,
                        1,
                        2
                )
        );
    }

    @Test
    void shouldReturnEmptyPageWhenNoStaffUsersMatch() throws Exception
    {
        when(staffUserQueryService.searchStaffUsers(any(StaffUserSearchRequest.class)))
                .thenReturn(new StaffUserPageResponse(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$._links.self.href").value(ENDPOINT + "?page=0&size=20"))
                .andExpect(jsonPath("$._links.prev").doesNotExist())
                .andExpect(jsonPath("$._links.next").doesNotExist())
                .andExpect(header().exists(CorrelationIdFilter.HEADER_NAME));
    }

    @Test
    void pageLinksEncodeSearchAndStopAtLastPage() throws Exception
    {
        when(staffUserQueryService.searchStaffUsers(any(StaffUserSearchRequest.class)))
                .thenReturn(new StaffUserPageResponse(List.of(), 1, 2, 4, 2));

        mockMvc.perform(get(ENDPOINT)
                        .param("search", "A+B & C")
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.self.href")
                        .value(ENDPOINT + "?page=1&size=2&search=A%2BB%20%26%20C"))
                .andExpect(jsonPath("$._links.prev.href")
                        .value(ENDPOINT + "?page=0&size=2&search=A%2BB%20%26%20C"))
                .andExpect(jsonPath("$._links.next").doesNotExist());
    }
    @Test
    void shouldReturnBadRequestWhenPageSizeExceedsMaximum() throws Exception
    {
        mockMvc.perform(get(ENDPOINT).param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("size"));
    }

    @Test
    void shouldReturnBadRequestWhenRoleIsUnknown() throws Exception
    {
        mockMvc.perform(get(ENDPOINT).param("role", "SUPERUSER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("role"));
    }

    @Test
    void createResponseSerializesNavigationAndLocation() throws Exception
    {
        UUID adminId = UUID.randomUUID();
        UUID staffId = UUID.randomUUID();
        StaffUserCommandService commands = mock(StaffUserCommandService.class);
        CreateStaffUserRequest request = new CreateStaffUserRequest(
                "Example Editor", "editor@example.com", StaffRole.EDITOR
        );
        when(commands.createStaffUser(eq(adminId), eq(request), anyString())).thenReturn(new StaffUserCreatedResponse(
                staffId, "Example Editor", "editor@example.com", StaffRole.EDITOR, AccountStatus.ACTIVE
        ));
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "HS256").subject(adminId.toString()).build();
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller(commands))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        try
        {
            mvc.perform(post(ENDPOINT).contentType(MediaType.APPLICATION_JSON).content("""
                    {"fullName":"Example Editor","email":"editor@example.com","role":"EDITOR"}
                    """))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", ENDPOINT + "/" + staffId))
                    .andExpect(jsonPath("$._links.self.href").value(ENDPOINT + "/" + staffId))
                    .andExpect(jsonPath("$._links.staffUsers.href").value(ENDPOINT))
                    .andExpect(jsonPath("$._links.self.method").value("GET"));
        }
        finally
        {
            SecurityContextHolder.clearContext();
        }
    }
    @Test
    void createStaffReturnsCreatedLocationAndPassesAdminId()
    {
        UUID adminId = UUID.randomUUID();
        UUID staffId = UUID.randomUUID();
        StaffUserCommandService commands = mock(StaffUserCommandService.class);
        var request = new CreateStaffUserRequest("Example Editor", "editor@example.com", StaffRole.EDITOR);
        var created = new StaffUserCreatedResponse(staffId, "Example Editor", "editor@example.com", StaffRole.EDITOR, AccountStatus.ACTIVE);
        Jwt admin = Jwt.withTokenValue("test").header("alg", "HS256").subject(adminId.toString()).build();
        MockHttpServletRequest servletRequest = new MockHttpServletRequest();
        String correlationId = "create-staff-controller-test";
        servletRequest.setAttribute(CorrelationIdFilter.REQUEST_ATTRIBUTE, correlationId);
        when(commands.createStaffUser(adminId, request, correlationId)).thenReturn(created);

        var response = controller(commands).createStaffUser(request, admin, servletRequest);

        assertEquals(201, response.getStatusCode().value());
        assertEquals("/api/v1/admin/users/" + staffId, response.getHeaders().getLocation().toString());
        assertEquals(created, response.getBody());
        assertEquals("/api/v1/admin/users/" + staffId, created.links().get("self").href());
        assertEquals("/api/v1/admin/users", created.links().get("staffUsers").href());
        verify(commands).createStaffUser(adminId, request, correlationId);
    }
}
