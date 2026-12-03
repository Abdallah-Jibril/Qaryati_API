package ps.qaryati.api.revisor.correctionsuggestion.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Records the revisor's decision on a visitor correction.
 *
 * @param decision whether to approve or reject the suggestion
 * @param expectedCurrentValue the queue's currentValue at the time of review, possibly null
 * @param note the rejection reason or optional approval comment
 */
public record ReviewVisitorCorrectionRequest(
        @NotNull Decision decision, String expectedCurrentValue, @Size(max = 500) String note)
{
    /** Decisions available for a submitted visitor correction. */
    public enum Decision { APPROVE, REJECT }

    /**
     * Trims the review note before validating it.
     *
     * @param decision the selected outcome
     * @param expectedCurrentValue the catalog value seen by the reviewer
     * @param note the optional text supplied with the decision
     */
    public ReviewVisitorCorrectionRequest
    {
        note = note == null ? null : note.strip();
    }

    /**
     * Checks that rejected corrections have a meaningful reason.
     *
     * @return whether the note satisfies the selected decision
     */
    @JsonIgnore
    @AssertTrue(message = "Rejecting a visitor correction requires a nonblank note.")
    public boolean isNoteValid()
    {
        return decision != Decision.REJECT || (note != null && !note.isBlank());
    }
}
