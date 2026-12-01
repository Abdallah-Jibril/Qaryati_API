package ps.qaryati.api.editorial.dashboard.api;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.editorial.dashboard.api.dto.EditorDashboardResponse;
import ps.qaryati.api.editorial.dashboard.application.EditorDashboardService;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

/** Serves the dashboard and workflow links scoped to the signed-in editor. */
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/editor/dashboard", produces = MediaType.APPLICATION_JSON_VALUE)
public class EditorDashboardController
{
    private static final Map<String, ApiLink> LINKS = Map.of(
            "self", new ApiLink("/api/v1/editor/dashboard", "GET"),
            "updateDrafts", new ApiLink("/api/v1/editor/drafts", "GET"));

    private final EditorDashboardService service;

    /** Returns draft, assignment, pending, approved, and rejected counts for the authenticated editor. */
    @GetMapping
    public ResponseEntity<EditorDashboardResponse> getDashboard(@AuthenticationPrincipal Jwt jwt)
    {
        var counts = service.summary(UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new EditorDashboardResponse(
                counts.updateDrafts(), counts.pendingReview(), counts.approved(),
                counts.rejected(), counts.newVillageAssignments(), LINKS));
    }
}
