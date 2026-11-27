package ps.qaryati.api.administration.villagesuggestion.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ReviewNewVillageSuggestionRequest(
        @NotNull Decision decision,
        UUID editorId,
        @Size(max = 500) String note
)
{
    public enum Decision { REJECT, ASSIGN_TO_EDITOR }

    public ReviewNewVillageSuggestionRequest
    {
        note = note == null ? null : note.strip();
    }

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
