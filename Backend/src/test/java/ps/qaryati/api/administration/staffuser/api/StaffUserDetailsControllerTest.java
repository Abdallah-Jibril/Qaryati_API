package ps.qaryati.api.administration.staffuser.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserDetailsResponse;
import ps.qaryati.api.administration.staffuser.application.StaffAccountStatusService;
import ps.qaryati.api.administration.staffuser.application.StaffUserCommandService;
import ps.qaryati.api.administration.staffuser.application.StaffUserNotFoundException;
import ps.qaryati.api.administration.staffuser.application.StaffUserProfileService;
import ps.qaryati.api.administration.staffuser.application.StaffUserQueryService;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StaffUserDetailsControllerTest
{
    private StaffUserQueryService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp()
    {
        service = mock(StaffUserQueryService.class);
        StaffUserCommandService commandService = mock(StaffUserCommandService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new StaffUserController(
                        service, commandService, mock(StaffAccountStatusService.class),
                        mock(StaffUserProfileService.class)
                ))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new CorrelationIdFilter())
                .build();
    }

    @Test
    void returnsEditorDetailsWithoutCredentials() throws Exception
    {
        UUID id = UUID.randomUUID();
        when(service.getStaffUserDetails(id)).thenReturn(new StaffUserDetailsResponse(
                id, "Example Editor", "editor@example.com", StaffRole.EDITOR,
                AccountStatus.ACTIVE, false, 3
        ));

        mockMvc.perform(get("/api/v1/admin/users/{userId}", id))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$._links.self.href").value("/api/v1/admin/users/" + id))
                .andExpect(jsonPath("$._links.staffUsers.href").value("/api/v1/admin/users"))
                .andExpect(jsonPath("$.email").value("editor@example.com"))
                .andExpect(jsonPath("$.role").value("EDITOR"))
                .andExpect(jsonPath("$.locked").value(false))
                .andExpect(jsonPath("$.returnedWorkCount").value(3))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        verify(service).getStaffUserDetails(id);
    }

    @Test
    void omitsReturnedWorkCountForAdmin() throws Exception
    {
        UUID id = UUID.randomUUID();
        when(service.getStaffUserDetails(id)).thenReturn(new StaffUserDetailsResponse(
                id, "Example Admin", "admin@example.com", StaffRole.ADMIN,
                AccountStatus.ACTIVE, false, null
        ));

        mockMvc.perform(get("/api/v1/admin/users/{userId}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnedWorkCount").doesNotExist());
    }

    @Test
    void returnsNotFoundForUnknownUser() throws Exception
    {
        UUID id = UUID.randomUUID();
        when(service.getStaffUserDetails(id)).thenThrow(new StaffUserNotFoundException());

        mockMvc.perform(get("/api/v1/admin/users/{userId}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("QRY-ADMIN-001"))
                .andExpect(jsonPath("$.detail").value("No staff user exists with the provided user ID."));
    }

    @Test
    void returnsBadRequestForInvalidUuid() throws Exception
    {
        mockMvc.perform(get("/api/v1/admin/users/{userId}", "invalid-id"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"))
                .andExpect(jsonPath("$.detail").value("The provided user ID is not a valid UUID."));
    }
}
