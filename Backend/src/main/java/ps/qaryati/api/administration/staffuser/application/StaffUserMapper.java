package ps.qaryati.api.administration.staffuser.application;

import org.springframework.data.domain.Page;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserCreatedResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserDetailsResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserPageResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserSummaryResponse;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.Objects;

/** Maps staff user records into the response model. */
public final class StaffUserMapper
{
    private static final String STAFF_USER_REQUIRED = "staffUser must not be null";

    /** Initializes a staff user mapper. */
    private StaffUserMapper()
    {
    }

    /**
     * Maps the supplied staff user data to summary form.
     *
     * @param staffUser the staff user supplied to this operation
     * @return the resulting staff user summary response
     */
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

    /**
     * Maps the supplied staff user data to page response form.
     *
     * @param staffUsers the staff users supplied to this operation
     * @return the resulting staff user page response
     */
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

    /**
     * Maps the supplied staff user data to created response form.
     *
     * @param staffUser the staff user supplied to this operation
     * @return the resulting staff user created response
     */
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

    /**
     * Maps the supplied staff user data to details form.
     *
     * @param staffUser the staff user supplied to this operation
     * @return the resulting staff user details response
     */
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
