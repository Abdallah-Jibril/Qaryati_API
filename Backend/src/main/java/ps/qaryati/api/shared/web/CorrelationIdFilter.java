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

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter
{
    public static final String HEADER_NAME = "X-Correlation-ID";

    public static final String REQUEST_ATTRIBUTE =
            CorrelationIdFilter.class.getName() + ".correlationId";

    private static final Pattern VALID_CORRELATION_ID =
            Pattern.compile("[A-Za-z0-9._-]{1,100}");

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

    public static String getCorrelationId(HttpServletRequest request)
    {
        Object correlationId = request.getAttribute(REQUEST_ATTRIBUTE);

        if (correlationId instanceof String value)
        {
            return value;
        }

        return UUID.randomUUID().toString();
    }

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