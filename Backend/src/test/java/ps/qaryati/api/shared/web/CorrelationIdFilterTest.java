package ps.qaryati.api.shared.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class CorrelationIdFilterTest
{
    private final CorrelationIdFilter correlationIdFilter =
            new CorrelationIdFilter();

    @Test
    void shouldPreserveValidSuppliedCorrelationId() throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader(CorrelationIdFilter.HEADER_NAME, "mobile-request-123");

        correlationIdFilter.doFilter(
                request,
                response,
                new MockFilterChain()
        );

        assertEquals(
                "mobile-request-123",
                response.getHeader(CorrelationIdFilter.HEADER_NAME)
        );
        assertEquals(
                "mobile-request-123",
                request.getAttribute(CorrelationIdFilter.REQUEST_ATTRIBUTE)
        );
    }

    @Test
    void shouldGenerateCorrelationIdWhenHeaderIsMissing() throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        correlationIdFilter.doFilter(
                request,
                response,
                new MockFilterChain()
        );

        String correlationId =
                response.getHeader(CorrelationIdFilter.HEADER_NAME);

        assertNotNull(correlationId);
        assertDoesNotThrow(() -> UUID.fromString(correlationId));
        assertEquals(
                correlationId,
                request.getAttribute(CorrelationIdFilter.REQUEST_ATTRIBUTE)
        );
    }

    @Test
    void shouldReplaceInvalidSuppliedCorrelationId() throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader(CorrelationIdFilter.HEADER_NAME, "invalid value with spaces");

        correlationIdFilter.doFilter(
                request,
                response,
                new MockFilterChain()
        );

        String correlationId =
                response.getHeader(CorrelationIdFilter.HEADER_NAME);

        assertNotEquals("invalid value with spaces", correlationId);
        assertDoesNotThrow(() -> UUID.fromString(correlationId));
    }
}
