package ps.qaryati.api.shared.error;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.net.URI;
import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler
{
    private static final Logger LOGGER =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final URI INTERNAL_SERVER_ERROR_TYPE =
            URI.create("https://api.qaryati.ps/problems/internal-server-error");

    private static final URI SERVICE_UNAVAILABLE_TYPE =
            URI.create("https://api.qaryati.ps/problems/service-unavailable");

    @ExceptionHandler({
            DataAccessResourceFailureException.class,
            CannotCreateTransactionException.class
    })
    public ResponseEntity<QaryatiProblem> handleServiceUnavailable(
            Exception exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.SERVICE_UNAVAILABLE,
                SERVICE_UNAVAILABLE_TYPE,
                "The requested service is temporarily unavailable.",
                "QRY-SVC-001",
                exception,
                request
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<QaryatiProblem> handleUnexpectedException(
            Exception exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                INTERNAL_SERVER_ERROR_TYPE,
                "An unexpected error occurred while processing the request.",
                "QRY-SYS-001",
                exception,
                request
        );
    }

    private ResponseEntity<QaryatiProblem> createProblem(
            HttpStatus status,
            URI type,
            String detail,
            String errorCode,
            Exception exception,
            HttpServletRequest request
    )
    {
        String correlationId = CorrelationIdFilter.getCorrelationId(request);

        LOGGER.error(
                "Request failed: errorCode={}, correlationId={}, method={}, path={}",
                errorCode,
                correlationId,
                request.getMethod(),
                request.getRequestURI(),
                exception
        );

        QaryatiProblem problem = new QaryatiProblem(
                type,
                status.getReasonPhrase(),
                status.value(),
                detail,
                URI.create(request.getRequestURI()),
                errorCode,
                Instant.now(),
                correlationId,
                List.of()
        );

        return ResponseEntity
                .status(status)
                .body(problem);
    }
}