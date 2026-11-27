package ps.qaryati.api.security.authentication.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.security.authentication.api.dto.ConfirmPasswordResetRequest;
import ps.qaryati.api.security.authentication.api.dto.LoginRequest;
import ps.qaryati.api.security.authentication.api.dto.LoginResponse;
import ps.qaryati.api.security.authentication.api.dto.PasswordResetConfirmedResponse;
import ps.qaryati.api.security.authentication.api.dto.PasswordResetRequestedResponse;
import ps.qaryati.api.security.authentication.api.dto.RequestPasswordResetRequest;
import ps.qaryati.api.security.authentication.application.AuthenticationService;
import ps.qaryati.api.security.authentication.application.PasswordResetConfirmService;
import ps.qaryati.api.security.authentication.application.PasswordResetRequestService;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

@RestController
@RequestMapping(
        value = "/api/v1/auth",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class AuthController
{
    private final AuthenticationService authenticationService;
    private final PasswordResetConfirmService passwordResetConfirmService;
    private final PasswordResetRequestService passwordResetRequestService;

    public AuthController(
            AuthenticationService authenticationService,
            PasswordResetConfirmService passwordResetConfirmService,
            PasswordResetRequestService passwordResetRequestService
    )
    {
        this.authenticationService = authenticationService;
        this.passwordResetConfirmService = passwordResetConfirmService;
        this.passwordResetRequestService = passwordResetRequestService;
    }

    @PostMapping(
            value = "/login",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest loginRequest, HttpServletRequest servletRequest
    )
    {
        LoginResponse loginResponse = authenticationService.login(
                loginRequest, CorrelationIdFilter.getCorrelationId(servletRequest)
        );

        return ResponseEntity.ok(loginResponse);
    }

    @PostMapping(
            value = "/password-reset/confirm",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<PasswordResetConfirmedResponse> confirmPasswordReset(
            @Valid @RequestBody ConfirmPasswordResetRequest request, HttpServletRequest servletRequest
    )
    {
        passwordResetConfirmService.confirmPasswordReset(request, CorrelationIdFilter.getCorrelationId(servletRequest));

        return ResponseEntity.ok(
                new PasswordResetConfirmedResponse(
                        "Password has been set successfully."
                )
        );
    }

    @PostMapping(
            value = "/password-reset/request",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<PasswordResetRequestedResponse> requestPasswordReset(
            @Valid @RequestBody RequestPasswordResetRequest request, HttpServletRequest servletRequest
    )
    {
        passwordResetRequestService.requestPasswordReset(request.email(), CorrelationIdFilter.getCorrelationId(servletRequest));

        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .cacheControl(CacheControl.noStore())
                .body(new PasswordResetRequestedResponse(
                        "If the account is eligible, a verification code will be sent."
                ));
    }
}
