package ps.qaryati.api.reference.citationassessment.application;

/** Reports that the authenticated staff member cannot assess the requested citation. */
public class CitationAssessmentAuthorizationException extends RuntimeException
{
    private static final long serialVersionUID = 1L;

    /** Initializes a citation assessment authorization exception. */
    public CitationAssessmentAuthorizationException()
    {
        super("The authenticated Revisor is not the Revisor selected for the active review cycle.");
    }
}
