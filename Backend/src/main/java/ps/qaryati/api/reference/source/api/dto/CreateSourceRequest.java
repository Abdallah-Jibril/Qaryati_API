package ps.qaryati.api.reference.source.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;
import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.SourceType;

/**
 * Validated input for create source.
 *
 * @param type the type supplied to this operation
 * @param title the title supplied to this operation
 * @param authorityType the authority type supplied to this operation
 * @param author the author supplied to this operation
 * @param publisher the publisher supplied to this operation
 * @param publicationYear the publication year supplied to this operation
 * @param url the URL supplied to this operation
 * @param notes the notes supplied to this operation
 */
public record CreateSourceRequest(
        @NotNull(message = "Type is required.")
        SourceType type,

        @NotBlank(message = "Title is required.")
        @Size(max = 100, message = "Title must not exceed 100 characters.")
        String title,

        @NotNull(message = "Authority type is required.")
        AuthorityType authorityType,

        @Size(max = 100, message = "Author must not exceed 100 characters.")
        String author,

        @Size(max = 100, message = "Publisher must not exceed 100 characters.")
        String publisher,

        @Min(value = 1000, message = "Publication year must be at least 1000.")
        @Max(value = 2200, message = "Publication year must not exceed 2200.")
        Integer publicationYear,

        @Size(max = 2048, message = "URL must not exceed 2048 characters.")
        @URL(message = "URL must be valid.")
        String url,

        String notes
)
{
}
