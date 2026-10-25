package ps.qaryati.api.security.authentication.api;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.security.authentication.api.dto.LoginRequest;
import ps.qaryati.api.security.authentication.api.dto.LoginResponse;
import ps.qaryati.api.security.authentication.application.AuthenticationService;

@RestController
@RequestMapping(
        value = "/api/v1/auth",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class AuthController
{
    private final AuthenticationService authenticationService;

    public AuthController(AuthenticationService authenticationService)
    {
        this.authenticationService = authenticationService;
    }

    @PostMapping(
            value = "/login",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest loginRequest
    )
    {
        LoginResponse loginResponse = authenticationService.login(loginRequest);

        return ResponseEntity.ok(loginResponse);
    }
}