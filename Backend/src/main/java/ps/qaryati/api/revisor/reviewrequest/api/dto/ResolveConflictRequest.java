package ps.qaryati.api.revisor.reviewrequest.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ps.qaryati.api.revisor.reviewrequest.domain.ConflictResolutionType;

import java.util.UUID;

/**
 * Resolves one conflict belonging to the exact active review cycle.
 *
 * @param reviewCycleId the cycle ID returned by review details
 * @param resolutionType the final resolution selected by the revisor
 * @param resolutionReason the meaningful rationale recorded in the audit trail
 */
public record ResolveConflictRequest(
        @NotNull UUID reviewCycleId,
        @NotNull ConflictResolutionType resolutionType,
        @NotBlank @Size(max = 500) String resolutionReason)
{
    /** Normalizes the rationale before validation, persistence, and auditing. */
    public ResolveConflictRequest
    {
        if (resolutionReason != null) resolutionReason = resolutionReason.strip();
    }
}
