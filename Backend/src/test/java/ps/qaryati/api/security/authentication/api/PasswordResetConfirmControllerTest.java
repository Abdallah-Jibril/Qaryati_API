package ps.qaryati.api.security.authentication.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ps.qaryati.api.security.authentication.application.AuthenticationService;
import ps.qaryati.api.security.authentication.application.InvalidPasswordResetCodeException;
import ps.qaryati.api.security.authentication.application.PasswordConfirmationMismatchException;
import ps.qaryati.api.security.authentication.application.PasswordResetConfirmService;
import ps.qaryati.api.security.authentication.application.PasswordResetRequestService;
import ps.qaryati.api.security.authentication.application.PasswordTooLongException;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PasswordResetConfirmControllerTest
{
    private static final String PATH = "/api/v1/auth/password-reset/confirm";
    private final PasswordResetConfirmService service = mock(PasswordResetConfirmService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(mock(AuthenticationService.class), service,
                        mock(PasswordResetRequestService.class)))
                .setControllerAdvice(new GlobalExceptionHandler()).addFilters(new CorrelationIdFilter()).build();
    }

    @Test
    void successfulConfirmationReturnsDocumentedMessage() throws Exception
    {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password has been set successfully."))
                .andExpect(jsonPath("$._links.login.href").value("/api/v1/auth/login"))
                .andExpect(jsonPath("$._links.login.method").value("POST"));
        verify(service).confirmPasswordReset(any(), anyString());
    }

    @Test
    void malformedCodeReturnsValidationErrorWithoutCallingService() throws Exception
    {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content(validBody().replace("012345", "123")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
        verifyNoInteractions(service);
    }

    @Test
    void unusableCodeReturnsGenericError() throws Exception
    {
        doThrow(new InvalidPasswordResetCodeException()).when(service).confirmPasswordReset(any(), anyString());
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("QRY-AUTH-006"));
    }

    @Test
    void mismatchAndLongPasswordReturnFieldErrors() throws Exception
    {
        doThrow(new PasswordConfirmationMismatchException()).doThrow(new PasswordTooLongException())
                .when(service).confirmPasswordReset(any(), anyString());
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("confirmPassword"));
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("newPassword"));
    }

    @Test
    void serviceFailuresReturnDocumentedServerResponses() throws Exception
    {
        doThrow(new DataAccessResourceFailureException("unavailable"))
                .doThrow(new IllegalStateException("unexpected"))
                .when(service).confirmPasswordReset(any(), anyString());
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("QRY-SVC-001"));
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.errorCode").value("QRY-SYS-001"));
    }

    private String validBody()
    {
        return """
                {"email":"editor@example.com","code":"012345",
                 "newPassword":"Password1!","confirmPassword":"Password1!"}
                """;
    }
}
