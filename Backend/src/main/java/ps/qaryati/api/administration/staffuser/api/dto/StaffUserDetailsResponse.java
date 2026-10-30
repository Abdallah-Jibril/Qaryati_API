package ps.qaryati.api.administration.staffuser.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;

import java.util.UUID;

public record StaffUserDetailsResponse(
        UUID id,
        String fullName,
        String email,
        StaffRole role,
        AccountStatus status,
        boolean locked,

        @JsonInclude(JsonInclude.Include.NON_NULL)
        Integer returnedWorkCount
)
{
}