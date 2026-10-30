package ps.qaryati.api.administration.staffuser.api;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserDetailsResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserPageResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserSearchRequest;
import ps.qaryati.api.administration.staffuser.application.StaffUserQueryService;

import java.util.UUID;

@RestController
@RequestMapping(
        value = "/api/v1/admin/users",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class StaffUserController
{
    private final StaffUserQueryService staffUserQueryService;

    public StaffUserController(
            StaffUserQueryService staffUserQueryService
    )
    {
        this.staffUserQueryService = staffUserQueryService;
    }

    @GetMapping
    public ResponseEntity<StaffUserPageResponse> listStaffUsers(
            @Valid @ModelAttribute StaffUserSearchRequest request
    )
    {
        StaffUserPageResponse response =
                staffUserQueryService.searchStaffUsers(request);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{userId}")
    public ResponseEntity<StaffUserDetailsResponse> getStaffUserDetails(
            @PathVariable UUID userId
    )
    {
        StaffUserDetailsResponse response =
                staffUserQueryService.getStaffUserDetails(userId);

        return ResponseEntity.ok(response);
    }
}