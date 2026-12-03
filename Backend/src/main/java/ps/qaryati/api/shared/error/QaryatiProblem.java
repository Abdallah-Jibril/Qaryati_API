package ps.qaryati.api.shared.error;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.net.URI;
import java.time.Instant;
import java.util.List;

/**
 * Structured error response with the HTTP status, stable application code, and request correlation identifier.
 *
 * @param type the type supplied to this operation
 * @param title the title supplied to this operation
 * @param status the status used for validation or filtering
 * @param detail the detail supplied to this operation
 * @param instance the instance supplied to this operation
 * @param errorCode the error code supplied to this operation
 * @param timestamp the timestamp supplied to this operation
 * @param correlationId the correlation identifier for tracing the request
 * @param fieldErrors the field errors included in this operation
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record QaryatiProblem(
        URI type,
        String title,
        int status,
        String detail,
        URI instance,
        String errorCode,
        Instant timestamp,
        String correlationId,
        List<FieldViolation> fieldErrors
)
{
    /**
     * Creates a qaryati problem with its required collaborators or values.
     *
     * @param type the type supplied to this operation
     * @param title the title supplied to this operation
     * @param status the status used for validation or filtering
     * @param detail the detail supplied to this operation
     * @param instance the instance supplied to this operation
     * @param errorCode the error code supplied to this operation
     * @param timestamp the timestamp supplied to this operation
     * @param correlationId the correlation identifier for tracing the request
     * @param fieldErrors the field errors included in this operation
     */
    public QaryatiProblem
    {
        fieldErrors = fieldErrors == null
                ? List.of()
                : List.copyOf(fieldErrors);
    }
}