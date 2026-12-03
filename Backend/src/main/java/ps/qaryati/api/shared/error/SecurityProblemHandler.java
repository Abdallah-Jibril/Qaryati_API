package ps.qaryati.api.shared.error;

import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/** Writes structured authentication and access-denied responses from Spring Security. */
@Component
public class SecurityProblemHandler
        implements AuthenticationEntryPoint, AccessDeniedHandler
{
    static final String ACCESS_DENIED_TYPE = "https://api.qaryati.ps/problems/admin-access-required";
    static final String ACCESS_DENIED_DETAIL = "You do not have permission to access this resource.";
    static final String ACCESS_DENIED_CODE = "QRY-AUTH-005";

    private final ObjectMapper objectMapper;

    /**
     * Creates a security problem handler with its required collaborators or values.
     *
     * @param objectMapper the object mapper used by this component
     */
    public SecurityProblemHandler(ObjectMapper objectMapper)
    {
        this.objectMapper = objectMapper;
    }

    /**
     * Returns a Bearer challenge and a structured HTTP 401 error.
     *
     * @param request the request values validated before applying the operation
     * @param response the HTTP response to populate
     * @param exception the authentication exception reported during the request
     * @throws IOException if the operation cannot be completed
     */
    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException
    {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");

        writeProblem(
                request,
                response,
                HttpStatus.UNAUTHORIZED,
                "https://api.qaryati.ps/problems/authentication-required",
                "A valid Bearer access token is required.",
                "QRY-AUTH-004"
        );
    }

    /**
     * Returns the structured HTTP 403 error for an authenticated caller without access.
     *
     * @param request the request values validated before applying the operation
     * @param response the HTTP response to populate
     * @param exception the access denied exception reported during the request
     * @throws IOException if the operation cannot be completed
     */
    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException exception
    ) throws IOException
    {
        writeProblem(
                request,
                response,
                HttpStatus.FORBIDDEN,
                ACCESS_DENIED_TYPE,
                ACCESS_DENIED_DETAIL,
                ACCESS_DENIED_CODE
        );
    }

    /**
     * Writes problem for the security problem handler.
     *
     * @param request the request values validated before applying the operation
     * @param response the HTTP response to populate
     * @param status the status used for validation or filtering
     * @param type the type supplied to this operation
     * @param detail the detail supplied to this operation
     * @param errorCode the error code supplied to this operation
     * @throws IOException if the operation cannot be completed
     */
    private void writeProblem(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String type,
            String detail,
            String errorCode
    ) throws IOException
    {
        String correlationId =
                CorrelationIdFilter.getCorrelationId(request);

        QaryatiProblem problem = new QaryatiProblem(
                URI.create(type),
                status.getReasonPhrase(),
                status.value(),
                detail,
                URI.create(request.getRequestURI()),
                errorCode,
                Instant.now(),
                correlationId,
                List.of()
        );

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(
                CorrelationIdFilter.HEADER_NAME,
                correlationId
        );

        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
