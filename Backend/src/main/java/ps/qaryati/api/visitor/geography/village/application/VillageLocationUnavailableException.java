package ps.qaryati.api.visitor.geography.village.application;

/** Reports a village without coordinates for a village-centered proximity search. */
public class VillageLocationUnavailableException extends RuntimeException
{
    /** Initializes a village location unavailable exception. */
    public VillageLocationUnavailableException()
    {
        super("The selected village has no published coordinates.");
    }
}
