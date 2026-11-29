package ps.qaryati.api.reference.citationassessment.application;

import org.springframework.http.HttpStatus;

/** Carries the response status and application code for a disallowed citation decision. */
public class CitationAssessmentStateException extends RuntimeException
{
    private static final long serialVersionUID = 1L;
    private final HttpStatus status;
    private final String code;

    /**
     * Creates a citation assessment state exception with its required collaborators or values.
     *
     * @param status the status used for validation or filtering
     * @param code the code that identifies or verifies the record
     * @param message the message supplied to this operation
     */
    private CitationAssessmentStateException(HttpStatus status, String code, String message)
    {
        super(message);
        this.status = status;
        this.code = code;
    }

    /**
     * Creates the citation assessment state error for the invalid decision case.
     *
     * @return the resulting citation assessment state exception
     */
    public static CitationAssessmentStateException invalidDecision()
    {
        return new CitationAssessmentStateException(HttpStatus.BAD_REQUEST, "QRY-REF-004",
                "Only ACCEPTED or REJECTED may be submitted as an assessment decision.");
    }

    /**
     * Creates the citation assessment state error for the missing rejection note case.
     *
     * @return the resulting citation assessment state exception
     */
    public static CitationAssessmentStateException missingRejectionNote()
    {
        return new CitationAssessmentStateException(HttpStatus.BAD_REQUEST, "QRY-REF-005",
                "A meaningful assessment note is required when citation evidence is rejected.");
    }

    /**
     * Creates the citation assessment state error for the request not pending review case.
     *
     * @return the resulting citation assessment state exception
     */
    public static CitationAssessmentStateException requestNotPendingReview()
    {
        return new CitationAssessmentStateException(HttpStatus.CONFLICT, "QRY-REF-006",
                "Citation evidence can only be assessed while its request is pending review.");
    }

    /**
     * Creates the citation assessment state error for the already assessed case.
     *
     * @return the resulting citation assessment state exception
     */
    public static CitationAssessmentStateException alreadyAssessed()
    {
        return new CitationAssessmentStateException(HttpStatus.CONFLICT, "QRY-REF-007",
                "Citation evidence has already been assessed.");
    }

    /**
     * Returns the status for the citation assessment state.
     *
     * @return the resulting HTTP status
     */
    public HttpStatus getStatus() { return status; }
    /**
     * Returns the code for the citation assessment state.
     *
     * @return the code value
     */
    public String getCode() { return code; }
}
