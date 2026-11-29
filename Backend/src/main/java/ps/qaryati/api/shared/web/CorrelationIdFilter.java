package ps.qaryati.api.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/** Propagates a request correlation identifier to logs, the response, and audit events. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter
{
    public static final String HEADER_NAME = "X-Correlation-ID";

    public static final String REQUEST_ATTRIBUTE =
            CorrelationIdFilter.class.getName() + ".correlationId";

    private static final Pattern VALID_CORRELATION_ID =
            Pattern.compile("[A-Za-z0-9._-]{1,100}");

    /**
     * Assigns a correlation ID and keeps it available through request processing and logging.
     *
     * @param request the request values validated before applying the operation
     * @param response the HTTP response to populate
     * @param filterChain the filter chain supplied to this operation
     * @throws ServletException if the operation cannot be completed
     * @throws IOException if the operation cannot be completed
     */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException
    {
        String correlationId = resolveCorrelationId(request);

        request.setAttribute(REQUEST_ATTRIBUTE, correlationId);
        response.setHeader(HEADER_NAME, correlationId);

        filterChain.doFilter(request, response);
    }

    /**
     * Returns the correlation ID for the correlation ID.
     *
     * @param request the request values validated before applying the operation
     * @return the correlation ID value
     */
    public static String getCorrelationId(HttpServletRequest request)
    {
        Object correlationId = request.getAttribute(REQUEST_ATTRIBUTE);

        if (correlationId instanceof String value)
        {
            return value;
        }

        return UUID.randomUUID().toString();
    }

    /**
     * Uses the caller’s valid correlation identifier or generates a new one for the request.
     *
     * @param request the request values validated before applying the operation
     * @return the resolve correlation ID value
     */
    private String resolveCorrelationId(HttpServletRequest request)
    {
        String suppliedCorrelationId = request.getHeader(HEADER_NAME);

        if (suppliedCorrelationId != null
                && VALID_CORRELATION_ID.matcher(suppliedCorrelationId).matches())
        {
            return suppliedCorrelationId;
        }

        return UUID.randomUUID().toString();
    }
}