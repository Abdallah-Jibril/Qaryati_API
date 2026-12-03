package ps.qaryati.api.security.authentication.domain;

/** Allowed password setup email job status values. */
public enum PasswordSetupEmailJobStatus
{
    PENDING,
    PROCESSING,
    SENT,
    FAILED,
    CANCELLED
}