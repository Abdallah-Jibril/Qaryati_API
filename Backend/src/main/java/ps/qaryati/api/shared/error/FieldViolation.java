package ps.qaryati.api.shared.error;

import java.io.Serializable;

public record FieldViolation(
        String field,
        String message,
        String code
) implements Serializable
{
    private static final long serialVersionUID = 1L;
}
