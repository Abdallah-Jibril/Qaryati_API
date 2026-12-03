package ps.qaryati.api.security.authentication.domain;

/** Lifecycle states of a password reset verification code. */
public enum PasswordResetCodeStatus
{
    ACTIVE,
    USED,
    EXPIRED,
    REVOKED
}