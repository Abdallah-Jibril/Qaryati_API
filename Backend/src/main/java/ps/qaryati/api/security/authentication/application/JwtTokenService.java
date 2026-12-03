package ps.qaryati.api.security.authentication.application;

import ps.qaryati.api.security.authentication.domain.StaffUser;

/** Contract for issuing staff access tokens after successful authentication. */
public interface JwtTokenService
{
    /**
     * Generates an access token for the JWT token workflow.
     *
     * @param staffUser the staff user supplied to this operation
     * @return the generate access token value
     */
    String generateAccessToken(StaffUser staffUser);
}