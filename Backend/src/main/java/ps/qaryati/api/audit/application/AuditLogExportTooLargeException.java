package ps.qaryati.api.audit.application;

public class AuditLogExportTooLargeException extends RuntimeException
{
    public AuditLogExportTooLargeException(int rowLimit)
    {
        super("The export exceeds " + rowLimit + " audit entries. Narrow the filters and try again.");
    }
}
