package ps.qaryati.api.audit.savedview.application;

import org.springframework.http.HttpStatus;

/** Carries a stable audit saved-view problem status and code. */
public class AuditLogSavedViewException extends RuntimeException
{
    private final HttpStatus status;
    private final String code;

    /** Associates the failure with its HTTP status and public problem code. */
    private AuditLogSavedViewException(HttpStatus status, String code, String message)
    {
        super(message);
        this.status = status;
        this.code = code;
    }

    /** Creates the error used when a view is missing or belongs to another revisor. */
    public static AuditLogSavedViewException notFound()
    {
        return new AuditLogSavedViewException(HttpStatus.NOT_FOUND, "QRY-AUD-002",
                "No audit-log saved view exists for the provided ID.");
    }

    /** Creates the conflict raised when the revisor already uses the requested name. */
    public static AuditLogSavedViewException duplicateName()
    {
        return new AuditLogSavedViewException(HttpStatus.CONFLICT, "QRY-AUD-003",
                "A saved audit-log view with this name already exists.");
    }

    /** Returns the HTTP status for the saved-view problem. */
    public HttpStatus getStatus() { return status; }

    /** Returns the stable public error code for the saved-view problem. */
    public String getCode() { return code; }
}
