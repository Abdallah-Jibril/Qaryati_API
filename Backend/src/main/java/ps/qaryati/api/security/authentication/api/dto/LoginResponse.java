package ps.qaryati.api.security.authentication.api.dto;

import ps.qaryati.api.security.authentication.domain.StaffRole;

public record LoginResponse(
        String accessToken,
        StaffRole role,
        long expiresIn
)
{
}