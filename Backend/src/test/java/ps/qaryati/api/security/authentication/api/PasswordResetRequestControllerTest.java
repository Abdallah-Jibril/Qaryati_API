package ps.qaryati.api.security.authentication.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ps.qaryati.api.security.authentication.application.AuthenticationService;
import ps.qaryati.api.security.authentication.application.PasswordResetConfirmService;
import ps.qaryati.api.security.authentication.application.PasswordResetRequestService;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PasswordResetRequestControllerTest
{
    private static final String PATH = "/api/v1/auth/password-reset/request";
    private static final String VALID_REQUEST = "{\"email\":\"editor@example.com\"}";
    private static final String VALIDATION_ERROR_CODE = "QRY-VAL-001";
    private static final String ERROR_CODE_PATH = "$.errorCode";
    private final PasswordResetRequestService service = mock(PasswordResetRequestService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(mock(AuthenticationService.class),
                        mock(PasswordResetConfirmService.class), service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new CorrelationIdFilter())
                .build();
    }

    @Test
    void acceptedRequestReturnsGenericMessageAndConfirmLink() throws Exception
    {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.message").value("If the account is eligible, a verification code will be sent."))
                .andExpect(jsonPath("$._links.confirm.href").value("/api/v1/auth/password-reset/confirm"))
                .andExpect(jsonPath("$._links.confirm.method").value("POST"));
        verify(service).requestPasswordReset(eq("editor@example.com"), anyString());
    }

    @Test
    void invalidOrMissingEmailReturnsValidationError() throws Exception
    {
        for (String body : new String[] {"{}", "{\"email\":\"bad-address\"}", "{\"email\":\"\"}"})
        {
            mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath(ERROR_CODE_PATH).value(VALIDATION_ERROR_CODE));
        }
        verifyNoInteractions(service);
    }

    @Test
    void tooLongEmailReturnsSizeValidationError() throws Exception
    {
        String email = "editor@" + "example.".repeat(12) + "com";

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE_PATH).value(VALIDATION_ERROR_CODE))
                .andExpect(jsonPath("$.fieldErrors[?(@.code == 'Size')]").isNotEmpty());
        verifyNoInteractions(service);
    }

    @Test
    void malformedJsonReturnsBadRequest() throws Exception
    {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE_PATH).value(VALIDATION_ERROR_CODE))
                .andExpect(jsonPath("$.detail").value("The request body or required parameters are invalid."));
        verifyNoInteractions(service);
    }

    @Test
    void serviceFailuresReturnDocumentedServerErrors() throws Exception
    {
        doThrow(new DataAccessResourceFailureException("unavailable"))
                .doThrow(new IllegalStateException("unexpected"))
                .when(service).requestPasswordReset(anyString(), anyString());

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(VALID_REQUEST))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath(ERROR_CODE_PATH).value("QRY-SVC-001"));
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(VALID_REQUEST))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath(ERROR_CODE_PATH).value("QRY-SYS-001"));
    }
}
