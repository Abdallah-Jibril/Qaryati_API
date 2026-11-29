package ps.qaryati.api.administration.villagesuggestion.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Validated input for review new village suggestion.
 *
 * @param decision the decision supplied to this operation
 * @param editorId the editor account ID
 * @param note the text recording the reason or source details
 */
public record ReviewNewVillageSuggestionRequest(
        @NotNull Decision decision,
        UUID editorId,
        @Size(max = 500) String note
)
{
    /** Allowed decision values for review new village suggestion. */
    public enum Decision { REJECT, ASSIGN_TO_EDITOR }

    /**
     * Creates a review new village suggestion request from the supplied values.
     *
     * @param decision the decision supplied to this operation
     * @param editorId the editor account ID
     * @param note the text recording the reason or source details
     */
    public ReviewNewVillageSuggestionRequest
    {
        note = note == null ? null : note.strip();
    }

    /**
     * Checks whether decision valid applies to the review new village suggestion.
     *
     * @return whether the stated condition holds
     */
    @JsonIgnore
    @AssertTrue(message = "Rejection requires a nonblank note and no editor ID. Assignment requires an editor ID.")
    public boolean isDecisionValid()
    {
        if (decision == Decision.REJECT)
        {
            return editorId == null && note != null && !note.isBlank();
        }
        return decision == null || editorId != null;
    }
}
