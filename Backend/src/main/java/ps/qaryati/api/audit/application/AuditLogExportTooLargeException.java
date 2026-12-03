package ps.qaryati.api.audit.application;

/** Reports that the matching audit records exceed the maximum export size. */
public class AuditLogExportTooLargeException extends RuntimeException
{
    /**
     * Creates an audit log export too large exception with its required collaborators or values.
     *
     * @param rowLimit the row limit supplied to this operation
     */
    public AuditLogExportTooLargeException(int rowLimit)
    {
        super("The export exceeds " + rowLimit + " audit entries. Narrow the filters and try again.");
    }
}
