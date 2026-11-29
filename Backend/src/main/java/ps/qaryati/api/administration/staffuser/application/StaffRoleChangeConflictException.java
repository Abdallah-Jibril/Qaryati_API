package ps.qaryati.api.administration.staffuser.application;

/** Reports a role change blocked by active work or the requirement to retain an administrator. */
public class StaffRoleChangeConflictException extends RuntimeException
{
    private final String errorCode;

    /**
     * Creates a staff role change conflict exception with its required collaborators or values.
     *
     * @param message the message supplied to this operation
     * @param errorCode the error code supplied to this operation
     */
    private StaffRoleChangeConflictException(String message, String errorCode)
    {
        super(message);
        this.errorCode = errorCode;
    }

    /**
     * Creates the staff role change conflict error for the last admin case.
     *
     * @return the resulting staff role change conflict exception
     */
    public static StaffRoleChangeConflictException lastAdmin()
    {
        return new StaffRoleChangeConflictException(
                "The last active administrator must retain the ADMIN role.",
                "QRY-ADMIN-004"
        );
    }

    /**
     * Creates the staff role change conflict error for the open work case.
     *
     * @return the resulting staff role change conflict exception
     */
    public static StaffRoleChangeConflictException openWork()
    {
        return new StaffRoleChangeConflictException(
                "Reassign the staff member's open work before changing their role.",
                "QRY-ADMIN-005"
        );
    }

    /**
     * Returns the error code for the staff role change conflict.
     *
     * @return the error code value
     */
    public String getErrorCode()
    {
        return errorCode;
    }
}
