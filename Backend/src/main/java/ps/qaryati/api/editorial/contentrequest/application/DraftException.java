package ps.qaryati.api.editorial.contentrequest.application;

import org.springframework.http.HttpStatus;
import ps.qaryati.api.shared.error.FieldViolation;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;

public class DraftException extends RuntimeException
{
    private static final long serialVersionUID = 1L;
    private final HttpStatus status;
    private final String code;
    private final ArrayList<FieldViolation> violations;

    public DraftException(HttpStatus status, String code, String message)
    {
        this(status, code, message, List.of());
    }

    private DraftException(HttpStatus status, String code, String message, List<FieldViolation> violations)
    {
        super(message);
        this.status = status;
        this.code = code;
        this.violations = new ArrayList<>(List.copyOf(violations));
    }

    public static DraftException invalid(List<FieldViolation> errors)
    {
        return new DraftException(HttpStatus.BAD_REQUEST, "QRY-VAL-001", "Request validation failed.", errors);
    }
    public static DraftException invalid(String field, String message)
    {
        return invalid(List.of(new FieldViolation(field, message, "INVALID_VALUE")));
    }
    public static DraftException conflict(String code)
    {
        return new DraftException(HttpStatus.CONFLICT, code, "The draft cannot be modified with this state or version.");
    }
    public static DraftException notFound()
    {
        return new DraftException(HttpStatus.NOT_FOUND, "QRY-EDT-404", "The requested resource was not found.");
    }
    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
    public List<FieldViolation> getViolations() { return Collections.unmodifiableList(violations); }
}
