package ps.qaryati.api.security.authentication.application;

import ps.qaryati.api.security.authentication.domain.StaffUser;

public interface JwtTokenService
{
    String generateAccessToken(StaffUser staffUser);
}