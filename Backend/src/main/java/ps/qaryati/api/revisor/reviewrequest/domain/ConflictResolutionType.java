package ps.qaryati.api.revisor.reviewrequest.domain;

/** Resolution choices supported by the conflict-cases schema. */
public enum ConflictResolutionType
{
    PREFER_STRONGER_EVIDENCE,
    KEEP_BOTH_SOURCED_VALUES,
    NOT_A_CONFLICT
}
