package ps.qaryati.api.administration.staffuser.api.dto;

import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;

import java.util.UUID;

public record StaffUserSummaryResponse(
        UUID id,
        String fullName,
        StaffRole role,
        AccountStatus status
)
{
}