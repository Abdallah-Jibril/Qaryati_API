package ps.qaryati.api.reference.citationassessment.application;

public class CitationAssessmentAuthorizationException extends RuntimeException
{
    private static final long serialVersionUID = 1L;

    public CitationAssessmentAuthorizationException()
    {
        super("The authenticated Revisor is not the Revisor selected for the active review cycle.");
    }
}
