package ps.qaryati.api.reference.citationassessment.application;

import org.springframework.http.HttpStatus;

public class CitationAssessmentStateException extends RuntimeException
{
    private static final long serialVersionUID = 1L;
    private final HttpStatus status;
    private final String code;

    private CitationAssessmentStateException(HttpStatus status, String code, String message)
    {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static CitationAssessmentStateException invalidDecision()
    {
        return new CitationAssessmentStateException(HttpStatus.BAD_REQUEST, "QRY-REF-004",
                "Only ACCEPTED or REJECTED may be submitted as an assessment decision.");
    }

    public static CitationAssessmentStateException missingRejectionNote()
    {
        return new CitationAssessmentStateException(HttpStatus.BAD_REQUEST, "QRY-REF-005",
                "A meaningful assessment note is required when citation evidence is rejected.");
    }

    public static CitationAssessmentStateException requestNotPendingReview()
    {
        return new CitationAssessmentStateException(HttpStatus.CONFLICT, "QRY-REF-006",
                "Citation evidence can only be assessed while its request is pending review.");
    }

    public static CitationAssessmentStateException alreadyAssessed()
    {
        return new CitationAssessmentStateException(HttpStatus.CONFLICT, "QRY-REF-007",
                "Citation evidence has already been assessed.");
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
}
