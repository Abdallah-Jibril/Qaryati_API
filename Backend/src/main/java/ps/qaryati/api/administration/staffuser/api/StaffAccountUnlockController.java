package ps.qaryati.api.administration.staffuser.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.administration.staffuser.api.dto.StaffAccountUnlockRequest;
import ps.qaryati.api.administration.staffuser.api.dto.StaffAccountUnlockResponse;
import ps.qaryati.api.administration.staffuser.application.StaffAccountUnlockService;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.UUID;

/** Clears a staff account's login lock and returns a link to its updated account details. */
@RestController
@RequestMapping(
        value = "/api/v1/admin/users/{userId}/unlock",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class StaffAccountUnlockController
{
    private final StaffAccountUnlockService staffAccountUnlockService;

    /**
     * Creates a staff account unlock controller with its required collaborators or values.
     *
     * @param staffAccountUnlockService the staff account unlock service used by this component
     */
    public StaffAccountUnlockController(StaffAccountUnlockService staffAccountUnlockService)
    {
        this.staffAccountUnlockService = staffAccountUnlockService;
    }

    /**
     * Clears a staff account’s lock and returns navigation to the updated account.
     *
     * @param userId the target staff account ID
     * @param request the request values validated before applying the operation
     * @param jwt the authenticated staff token
     * @param servletRequest the HTTP request carrying the correlation identifier
     * @return the HTTP response with its status, headers, and response body
     */
    @PatchMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<StaffAccountUnlockResponse> unlockStaffAccount(
            @PathVariable UUID userId,
            @Valid @RequestBody StaffAccountUnlockRequest request,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest servletRequest
    )
    {
        StaffAccountUnlockResponse response = staffAccountUnlockService.unlock(
                UUID.fromString(jwt.getSubject()),
                userId,
                request.reason(),
                CorrelationIdFilter.getCorrelationId(servletRequest)
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }
}
