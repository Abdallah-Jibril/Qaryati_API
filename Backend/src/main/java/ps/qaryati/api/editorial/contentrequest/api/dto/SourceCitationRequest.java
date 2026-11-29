package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.UUID;
import jakarta.validation.constraints.*;
/**
 * Validated input for source citation.
 *
 * @param sourceId the catalog source ID
 * @param pageNumber the page number supplied to this operation
 * @param sectionName the section name supplied to this operation
 * @param referenceNote the reference note supplied to this operation
 */
public record SourceCitationRequest(@NotNull UUID sourceId, @Size(max = 50) String pageNumber,
        @Size(max = 200) String sectionName, String referenceNote)
{

    /**
     * Rejects unknown during the source citation operation.
     *
     * @param name the name used for lookup or display
     * @param value the value to convert or validate
     */
    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void rejectUnknown(String name, Object value)
    {
        throw new IllegalArgumentException("Unknown field: " + name);
    }
}
