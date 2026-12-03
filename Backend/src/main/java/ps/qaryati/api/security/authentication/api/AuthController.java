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

/** Authenticates staff and handles the two-step password reset workflow. Reset requests use a generic response. */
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

    /**
     * Creates an auth controller with its required collaborators or values.
     *
     * @param authenticationService the authentication service used by this component
     * @param passwordResetConfirmService the password reset confirm service used by this component
     * @param passwordResetRequestService the password reset request service used by this component
     */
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

    /**
     * Validates staff credentials and returns the signed access token for the account’s current role.
     *
     * @param loginRequest the login request supplied to this operation
     * @param servletRequest the HTTP request carrying the correlation identifier
     * @return the HTTP response with its status, headers, and response body
     */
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

    /**
     * Consumes a valid reset code and sets the new password before returning a link to sign in.
     *
     * @param request the request values validated before applying the operation
     * @param servletRequest the HTTP request carrying the correlation identifier
     * @return the HTTP response with its status, headers, and response body
     */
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

    /**
     * Accepts a password reset request using the same response for registered and unknown addresses.
     *
     * @param request the request values validated before applying the operation
     * @param servletRequest the HTTP request carrying the correlation identifier
     * @return the HTTP response with its status, headers, and response body
     */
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
