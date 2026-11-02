package ps.qaryati.api.administration.staffuser.application;

import org.springframework.data.domain.Page;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserCreatedResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserDetailsResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserPageResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserSummaryResponse;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.Objects;

public final class StaffUserMapper
{
    private static final String STAFF_USER_REQUIRED = "staffUser must not be null";

    private StaffUserMapper()
    {
    }

    public static StaffUserSummaryResponse toSummary(StaffUser staffUser)
    {
        Objects.requireNonNull(staffUser, STAFF_USER_REQUIRED);

        return new StaffUserSummaryResponse(
                staffUser.getId(),
                staffUser.getFullName(),
                staffUser.getRole(),
                staffUser.getAccountStatus()
        );
    }

    public static StaffUserPageResponse toPageResponse(
            Page<StaffUser> staffUsers
    )
    {
        Objects.requireNonNull(staffUsers, "staffUsers must not be null");

        return new StaffUserPageResponse(
                staffUsers.getContent()
                        .stream()
                        .map(StaffUserMapper::toSummary)
                        .toList(),
                staffUsers.getNumber(),
                staffUsers.getSize(),
                staffUsers.getTotalElements(),
                staffUsers.getTotalPages()
        );
    }

    public static StaffUserCreatedResponse toCreatedResponse(StaffUser staffUser)
    {
        Objects.requireNonNull(staffUser, STAFF_USER_REQUIRED);

        return new StaffUserCreatedResponse(
                staffUser.getId(),
                staffUser.getFullName(),
                staffUser.getEmail(),
                staffUser.getRole(),
                staffUser.getAccountStatus()
        );
    }

    public static StaffUserDetailsResponse toDetails(StaffUser staffUser)
    {
        Objects.requireNonNull(staffUser, STAFF_USER_REQUIRED);

        Integer returnedWorkCount = null;

        if (staffUser.getRole() == StaffRole.EDITOR)
        {
            returnedWorkCount = staffUser.getRejectedSubmissionCount();
        }

        return new StaffUserDetailsResponse(
                staffUser.getId(),
                staffUser.getFullName(),
                staffUser.getEmail(),
                staffUser.getRole(),
                staffUser.getAccountStatus(),
                staffUser.isLocked(),
                returnedWorkCount
        );
    }
}
