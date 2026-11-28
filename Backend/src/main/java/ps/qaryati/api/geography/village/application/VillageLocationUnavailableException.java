package ps.qaryati.api.geography.village.application;

public class VillageLocationUnavailableException extends RuntimeException
{
    public VillageLocationUnavailableException()
    {
        super("The selected village has no published coordinates.");
    }
}
