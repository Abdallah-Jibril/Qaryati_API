package ps.qaryati.api.editorial.contentrequest.application;

import org.springframework.http.HttpStatus;
import ps.qaryati.api.shared.error.FieldViolation;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;

/** Carries the editor workflow’s HTTP status, application code, and field violations. */
public class DraftException extends RuntimeException
{
    private static final long serialVersionUID = 1L;
    private final HttpStatus status;
    private final String code;
    private final ArrayList<FieldViolation> violations;

    /**
     * Creates a draft exception with its required collaborators or values.
     *
     * @param status the status used for validation or filtering
     * @param code the code that identifies or verifies the record
     * @param message the message supplied to this operation
     */
    public DraftException(HttpStatus status, String code, String message)
    {
        this(status, code, message, List.of());
    }

    /**
     * Creates a draft exception with its required collaborators or values.
     *
     * @param status the status used for validation or filtering
     * @param code the code that identifies or verifies the record
     * @param message the message supplied to this operation
     * @param violations the violations included in this operation
     */
    private DraftException(HttpStatus status, String code, String message, List<FieldViolation> violations)
    {
        super(message);
        this.status = status;
        this.code = code;
        this.violations = new ArrayList<>(List.copyOf(violations));
    }

    /**
     * Creates the draft error for the invalid case.
     *
     * @param errors the errors included in this operation
     * @return the resulting draft exception
     */
    public static DraftException invalid(List<FieldViolation> errors)
    {
        return new DraftException(HttpStatus.BAD_REQUEST, "QRY-VAL-001", "Request validation failed.", errors);
    }
    /**
     * Creates the draft error for the invalid case.
     *
     * @param field the field supplied to this operation
     * @param message the message supplied to this operation
     * @return the resulting draft exception
     */
    public static DraftException invalid(String field, String message)
    {
        return invalid(List.of(new FieldViolation(field, message, "INVALID_VALUE")));
    }
    /**
     * Creates the draft error for the conflict case.
     *
     * @param code the code that identifies or verifies the record
     * @return the resulting draft exception
     */
    public static DraftException conflict(String code)
    {
        return new DraftException(HttpStatus.CONFLICT, code, "The draft cannot be modified with this state or version.");
    }
    /**
     * Creates the draft error for the not found case.
     *
     * @return the resulting draft exception
     */
    public static DraftException notFound()
    {
        return new DraftException(HttpStatus.NOT_FOUND, "QRY-EDT-404", "The requested resource was not found.");
    }
    /**
     * Returns the status for the draft.
     *
     * @return the resulting HTTP status
     */
    public HttpStatus getStatus() { return status; }
    /**
     * Returns the code for the draft.
     *
     * @return the code value
     */
    public String getCode() { return code; }
    /**
     * Returns the violations for the draft.
     *
     * @return the matching results in response order
     */
    public List<FieldViolation> getViolations() { return Collections.unmodifiableList(violations); }
}
