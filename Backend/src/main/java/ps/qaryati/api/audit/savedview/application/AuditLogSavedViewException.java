package ps.qaryati.api.audit.savedview.application;

import org.springframework.http.HttpStatus;

/** Carries a stable audit saved-view problem status and code. */
public class AuditLogSavedViewException extends RuntimeException
{
    private final HttpStatus status;
    private final String code;

    private AuditLogSavedViewException(HttpStatus status, String code, String message)
    {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static AuditLogSavedViewException notFound()
    {
        return new AuditLogSavedViewException(HttpStatus.NOT_FOUND, "QRY-AUD-002",
                "No audit-log saved view exists for the provided ID.");
    }

    public static AuditLogSavedViewException duplicateName()
    {
        return new AuditLogSavedViewException(HttpStatus.CONFLICT, "QRY-AUD-003",
                "A saved audit-log view with this name already exists.");
    }

    public HttpStatus getStatus() { return status; }

    public String getCode() { return code; }
}
