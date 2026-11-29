package ps.qaryati.api.administration.alert.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.administration.alert.domain.SystemAlert;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * API representation of system alert status.
 *
 * @param id the identifier of the requested record
 * @param userId the target staff account ID
 * @param previousStatus the previous status supplied to this operation
 * @param status the status used for validation or filtering
 * @param reviewedByAdminId the reviewed by admin ID ID
 * @param reviewedAt the reviewed at supplied to this operation
 * @param closedAt the closed at supplied to this operation
 * @param resolutionAction the resolution action supplied to this operation
 * @param resolutionNote the resolution note supplied to this operation
 * @param links the links supplied to this operation
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SystemAlertStatusResponse(
        UUID id,
        UUID userId,
        SystemAlert.Status previousStatus,
        SystemAlert.Status status,
        UUID reviewedByAdminId,
        Instant reviewedAt,
        Instant closedAt,
        SystemAlert.ResolutionAction resolutionAction,
        String resolutionNote,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
}
