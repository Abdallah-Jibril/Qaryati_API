package ps.qaryati.api.shared.error;

import java.io.Serializable;

/**
 * Names an invalid request field and describes how it failed validation.
 *
 * @param field the field supplied to this operation
 * @param message the message supplied to this operation
 * @param code the code that identifies or verifies the record
 */
public record FieldViolation(
        String field,
        String message,
        String code
) implements Serializable
{
    private static final long serialVersionUID = 1L;
}
