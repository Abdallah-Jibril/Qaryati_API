package ps.qaryati.api.security.authentication.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
                        .content("{\"email\":\"editor@example.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.message").value("If the account is eligible, a verification code will be sent."))
                .andExpect(jsonPath("$._links.confirm.href").value("/api/v1/auth/password-reset/confirm"))
                .andExpect(jsonPath("$._links.confirm.method").value("POST"));
        verify(service).requestPasswordReset("editor@example.com");
    }

    @Test
    void invalidOrMissingEmailReturnsValidationError() throws Exception
    {
        for (String body : new String[] {"{}", "{\"email\":\"bad-address\"}", "{\"email\":\"\"}"})
        {
            mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
        }
        verifyNoInteractions(service);
    }
}
