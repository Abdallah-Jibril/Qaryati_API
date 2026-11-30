package ps.qaryati.api.revisor.reviewrequest.application;

import org.springframework.http.HttpStatus;

/** Carries the status and application error code for an unavailable or invalid review. */
public class ReviewCycleException extends RuntimeException
{
    private final HttpStatus status;
    private final String code;

    /**
     * Creates a review cycle exception with its required collaborators or values.
     *
     * @param status the status used for validation or filtering
     * @param code the code that identifies or verifies the record
     * @param message the message supplied to this operation
     */
    private ReviewCycleException(HttpStatus status, String code, String message)
    {
        super(message);
        this.status = status;
        this.code = code;
    }

    /**
     * Creates the review cycle error for the forbidden case.
     *
     * @return the resulting review cycle exception
     */
    public static ReviewCycleException forbidden()
    {
        return new ReviewCycleException(HttpStatus.FORBIDDEN, "QRY-REV-001",
                "This review request is assigned to another Revisor.");
    }

    /**
     * Creates the review cycle error for the not found case.
     *
     * @return the resulting review cycle exception
     */
    public static ReviewCycleException notFound()
    {
        return new ReviewCycleException(HttpStatus.NOT_FOUND, "QRY-REV-002",
                "No review exists for the provided request ID.");
    }

    /**
     * Reports that the supplied village ID has no new-village draft request.
     *
     * @return the missing draft error
     */
    public static ReviewCycleException newVillageDraftNotFound()
    {
        return new ReviewCycleException(HttpStatus.NOT_FOUND, "QRY-REV-002",
                "No new-village draft exists for the provided village ID.");
    }

    /**
     * Creates the review cycle error for the inactive case.
     *
     * @return the resulting review cycle exception
     */
    public static ReviewCycleException inactive()
    {
        return new ReviewCycleException(HttpStatus.CONFLICT, "QRY-REV-003",
                "The request or its current review cycle is no longer active.");
    }

    /**
     * Creates the review cycle error for the integrity failure case.
     *
     * @return the resulting review cycle exception
     */
    public static ReviewCycleException integrityFailure()
    {
        return new ReviewCycleException(HttpStatus.INTERNAL_SERVER_ERROR, "QRY-REV-004",
                "The stored review snapshot failed its integrity check.");
    }

    /**
     * Reports that submitted content can no longer be applied to the current records.
     *
     * @return the conflict describing an inapplicable change
     */
    public static ReviewCycleException contentConflict()
    {
        return new ReviewCycleException(HttpStatus.CONFLICT, "QRY-REV-005",
                "The reviewed changes cannot be applied to the current village data.");
    }

    /**
     * Reports a conflict that must be resolved before approval.
     *
     * @return the conflict describing why approval is blocked
     */
    public static ReviewCycleException unresolvedConflict()
    {
        return new ReviewCycleException(HttpStatus.CONFLICT, "QRY-REV-006",
                "Resolve the outstanding content conflict before approving this request.");
    }

    /**
     * Reports that no conflict associated with the active review has the supplied ID.
     *
     * @return the missing conflict error
     */
    public static ReviewCycleException conflictNotFound()
    {
        return new ReviewCycleException(HttpStatus.NOT_FOUND, "QRY-REV-007",
                "No conflict exists for the provided active review and conflict IDs.");
    }

    /**
     * Reports that the conflict already has a final resolution.
     *
     * @return the final conflict state error
     */
    public static ReviewCycleException conflictAlreadyResolved()
    {
        return new ReviewCycleException(HttpStatus.CONFLICT, "QRY-REV-008",
                "This conflict has already been resolved.");
    }

    /**
     * Returns the status for the review cycle.
     *
     * @return the resulting HTTP status
     */
    public HttpStatus getStatus() { return status; }
    /**
     * Returns the code for the review cycle.
     *
     * @return the code value
     */
    public String getCode() { return code; }
}
