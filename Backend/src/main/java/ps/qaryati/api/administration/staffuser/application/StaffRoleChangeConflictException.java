package ps.qaryati.api.administration.staffuser.application;

public class StaffRoleChangeConflictException extends RuntimeException
{
    private final String errorCode;

    private StaffRoleChangeConflictException(String message, String errorCode)
    {
        super(message);
        this.errorCode = errorCode;
    }

    public static StaffRoleChangeConflictException lastAdmin()
    {
        return new StaffRoleChangeConflictException(
                "The last active administrator must retain the ADMIN role.",
                "QRY-ADMIN-004"
        );
    }

    public static StaffRoleChangeConflictException openWork()
    {
        return new StaffRoleChangeConflictException(
                "Reassign the staff member's open work before changing their role.",
                "QRY-ADMIN-005"
        );
    }

    public String getErrorCode()
    {
        return errorCode;
    }
}
