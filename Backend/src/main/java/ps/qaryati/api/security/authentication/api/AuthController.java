package ps.qaryati.api.security.authentication.api;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.security.authentication.api.dto.ConfirmPasswordResetRequest;
import ps.qaryati.api.security.authentication.api.dto.LoginRequest;
import ps.qaryati.api.security.authentication.api.dto.LoginResponse;
import ps.qaryati.api.security.authentication.api.dto.PasswordResetConfirmedResponse;
import ps.qaryati.api.security.authentication.application.AuthenticationService;
import ps.qaryati.api.security.authentication.application.PasswordResetConfirmService;

@RestController
@RequestMapping(
        value = "/api/v1/auth",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class AuthController
{
    private final AuthenticationService authenticationService;
    private final PasswordResetConfirmService passwordResetConfirmService;

    public AuthController(
            AuthenticationService authenticationService,
            PasswordResetConfirmService passwordResetConfirmService
    )
    {
        this.authenticationService = authenticationService;
        this.passwordResetConfirmService = passwordResetConfirmService;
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

    @PostMapping(
            value = "/password-reset/confirm",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<PasswordResetConfirmedResponse> confirmPasswordReset(
            @Valid @RequestBody ConfirmPasswordResetRequest request
    )
    {
        passwordResetConfirmService.confirmPasswordReset(request);

        return ResponseEntity.ok(
                new PasswordResetConfirmedResponse(
                        "Password has been set successfully."
                )
        );
    }
}