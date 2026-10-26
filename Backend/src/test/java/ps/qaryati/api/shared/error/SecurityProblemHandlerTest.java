package ps.qaryati.api.shared.error;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityProblemHandlerTest
{
    private SecurityProblemHandler handler;

    @BeforeEach
    void setUp()
    {
        handler = new SecurityProblemHandler(JsonMapper.builder().build());
    }

    @Test
    void shouldWriteUnauthorizedProblemAndBearerChallenge() throws Exception
    {
        MockHttpServletRequest request = request("/api/v1/admin/users");
        request.setAttribute(
                CorrelationIdFilter.REQUEST_ATTRIBUTE,
                "missing-token-request"
        );
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.commence(
                request,
                response,
                new BadCredentialsException("Invalid token")
        );

        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertEquals(401, response.getStatus());
        assertEquals("Bearer", response.getHeader(HttpHeaders.WWW_AUTHENTICATE));
        assertTrue(response.getContentType().startsWith("application/json"));
        assertEquals(
                "missing-token-request",
                response.getHeader(CorrelationIdFilter.HEADER_NAME)
        );
        assertTrue(body.contains("authentication-required"));
        assertTrue(body.contains("QRY-AUTH-004"));
        assertTrue(body.contains("missing-token-request"));
    }

    @Test
    void shouldWriteForbiddenProblemForAuthenticatedNonAdmin() throws Exception
    {
        MockHttpServletRequest request = request("/api/v1/admin/users");
        request.setAttribute(
                CorrelationIdFilter.REQUEST_ATTRIBUTE,
                "non-admin-request"
        );
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(
                request,
                response,
                new AccessDeniedException("Admin role required")
        );

        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertEquals(403, response.getStatus());
        assertTrue(response.getContentType().startsWith("application/json"));
        assertEquals(
                "non-admin-request",
                response.getHeader(CorrelationIdFilter.HEADER_NAME)
        );
        assertTrue(body.contains("admin-access-required"));
        assertTrue(body.contains("QRY-AUTH-005"));
        assertTrue(body.contains("non-admin-request"));
    }

    private MockHttpServletRequest request(String requestUri)
    {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI(requestUri);
        return request;
    }
}
