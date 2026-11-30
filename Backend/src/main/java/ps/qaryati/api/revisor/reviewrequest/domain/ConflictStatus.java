package ps.qaryati.api.revisor.reviewrequest.domain;

/** Lifecycle states supported by the conflict-cases schema. */
public enum ConflictStatus
{
    POTENTIAL,
    CONFIRMED,
    RESOLVED,
    NOT_A_CONFLICT;

    /**
     * Indicates whether an assigned revisor may record the conflict's first and only resolution.
     *
     * @return whether the conflict is unresolved
     */
    public boolean isOpen()
    {
        return this == POTENTIAL || this == CONFIRMED;
    }
}
