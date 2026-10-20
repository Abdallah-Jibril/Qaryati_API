package ps.qaryati.api.shared.error;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.net.URI;
import java.time.Instant;
import java.util.List;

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
    public QaryatiProblem
    {
        fieldErrors = fieldErrors == null
                ? List.of()
                : List.copyOf(fieldErrors);
    }
}