package ps.qaryati.api.revisor.reviewrequest.api;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.revisor.reviewrequest.api.dto.NewVillageDraftReviewResponse;
import ps.qaryati.api.revisor.reviewrequest.application.NewVillageDraftReviewService;

import java.util.UUID;

/** Returns submitted new-village drafts to their assigned revisors. */
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/revisor/new-village-drafts", produces = MediaType.APPLICATION_JSON_VALUE)
public class RevisorNewVillageDraftController
{
    private final NewVillageDraftReviewService drafts;

    /**
     * Retrieves the active, verified submission for a new village.
     *
     * @param jwt the authenticated revisor's token
     * @param villageId the unpublished village ID
     * @return the submitted draft and its review links
     */
    @GetMapping("/{villageId}")
    public ResponseEntity<NewVillageDraftReviewResponse> detail(@AuthenticationPrincipal Jwt jwt,
                                                                @PathVariable UUID villageId)
    {
        var draft = drafts.detail(UUID.fromString(jwt.getSubject()), villageId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(draft);
    }
}
