package ps.qaryati.api.security.authentication.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ps.qaryati.api.security.authentication.api.dto.LoginRequest;
import ps.qaryati.api.security.authentication.api.dto.LoginResponse;
import ps.qaryati.api.security.authentication.application.AccountLockedException;
import ps.qaryati.api.security.authentication.application.AccountNotActiveException;
import ps.qaryati.api.security.authentication.application.AuthenticationService;
import ps.qaryati.api.security.authentication.application.InvalidCredentialsException;
import ps.qaryati.api.security.authentication.application.PasswordResetConfirmService;
import ps.qaryati.api.security.authentication.application.PasswordResetRequestService;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest
{
    private static final String ENDPOINT = "/api/v1/auth/login";

    private AuthenticationService authenticationService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp()
    {
        authenticationService = mock(AuthenticationService.class);

        mockMvc = MockMvcBuilders
                .standaloneSetup(new AuthController(
                        authenticationService,
                        mock(PasswordResetConfirmService.class),
                        mock(PasswordResetRequestService.class)
                ))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new CorrelationIdFilter())
                .build();
    }

    @Test
    void shouldReturnAccessTokenWhenLoginIsSuccessful() throws Exception
    {
        when(authenticationService.login(any(LoginRequest.class), anyString()))
                .thenReturn(new LoginResponse(
                        "access-token",
                        StaffRole.ADMIN,
                        28_800
                ));

        mockMvc.perform(
                        post(ENDPOINT)
                                .header(
                                        CorrelationIdFilter.HEADER_NAME,
                                        "test-request-123"
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequest())
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string(
                        CorrelationIdFilter.HEADER_NAME,
                        "test-request-123"
                ))
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$._links.staffUsers.href").value("/api/v1/admin/users"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.expiresIn").value(28_800));

        verify(authenticationService).login(any(LoginRequest.class), eq("test-request-123"));
    }

    @ParameterizedTest
    @EnumSource(value = StaffRole.class, names = {"EDITOR", "REVISOR"})
    void nonAdminDoesNotReceiveAdminLinks(StaffRole role) throws Exception
    {
        when(authenticationService.login(any(LoginRequest.class), anyString()))
                .thenReturn(new LoginResponse("access-token", role, 300));

        mockMvc.perform(loginRequest())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.staffUsers").doesNotExist())
                .andExpect(jsonPath("$._links.governorates.href")
                        .value("/api/v1/geography/governorates"));
    }
    @Test
    void shouldReturnValidationProblemForInvalidRequest() throws Exception
    {
        mockMvc.perform(
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "email": "not-an-email",
                                          "password": ""
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value(
                        "https://api.qaryati.ps/problems/validation-error"
                ))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"))
                .andExpect(jsonPath("$.instance").value(ENDPOINT))
                .andExpect(jsonPath("$.fieldErrors").isArray())
                .andExpect(jsonPath("$.fieldErrors").isNotEmpty());

        verifyNoInteractions(authenticationService);
    }

    @Test
    void shouldReturnUnauthorizedProblemForInvalidCredentials() throws Exception
    {
        when(authenticationService.login(any(LoginRequest.class), anyString()))
                .thenThrow(new InvalidCredentialsException());

        mockMvc.perform(loginRequest())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value(
                        "https://api.qaryati.ps/problems/invalid-credentials"
                ))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Invalid email or password."))
                .andExpect(jsonPath("$.errorCode").value("QRY-AUTH-001"))
                .andExpect(jsonPath("$.instance").value(ENDPOINT));
    }

    @Test
    void shouldReturnForbiddenProblemForInactiveAccount() throws Exception
    {
        when(authenticationService.login(any(LoginRequest.class), anyString()))
                .thenThrow(new AccountNotActiveException());

        mockMvc.perform(loginRequest())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value(
                        "https://api.qaryati.ps/problems/account-not-active"
                ))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value(
                        "This staff account is not active."
                ))
                .andExpect(jsonPath("$.errorCode").value("QRY-AUTH-003"))
                .andExpect(jsonPath("$.instance").value(ENDPOINT));
    }

    @Test
    void shouldReturnLockedProblemForLockedAccount() throws Exception
    {
        when(authenticationService.login(any(LoginRequest.class), anyString()))
                .thenThrow(new AccountLockedException());

        mockMvc.perform(loginRequest())
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.type").value(
                        "https://api.qaryati.ps/problems/account-locked"
                ))
                .andExpect(jsonPath("$.title").value("Locked"))
                .andExpect(jsonPath("$.status").value(423))
                .andExpect(jsonPath("$.detail").value(
                        "This account is locked. Reset the password to regain access."
                ))
                .andExpect(jsonPath("$.errorCode").value("QRY-AUTH-002"))
                .andExpect(jsonPath("$.instance").value(ENDPOINT));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder loginRequest()
    {
        return post(ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .content(validRequest());
    }

    private String validRequest()
    {
        return """
                {
                  "email": "admin@qaryati.ps",
                  "password": "ExamplePassword123!"
                }
                """;
    }
}
