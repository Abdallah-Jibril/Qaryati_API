package ps.qaryati.api.security.config;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.util.Optional;
import java.util.UUID;

/** Checks the token version against the current staff account to reject revoked tokens. */
@Component
public class JwtTokenVersionValidator implements OAuth2TokenValidator<Jwt>
{
    private static final OAuth2Error INVALID_TOKEN = new OAuth2Error(
            "invalid_token",
            "The access token is invalid.",
            null
    );

    private final StaffUserRepository staffUserRepository;

    /**
     * Creates a JWT token version validator with its required collaborators or values.
     *
     * @param staffUserRepository the staff user repository used by this component
     */
    public JwtTokenVersionValidator(StaffUserRepository staffUserRepository)
    {
        this.staffUserRepository = staffUserRepository;
    }

    /**
     * Checks the input against the JWT token version rules.
     *
     * @param jwt the authenticated staff token
     * @return the resulting o auth2 token validator result
     */
    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt)
    {
        UUID staffUserId;

        try
        {
            staffUserId = UUID.fromString(jwt.getSubject());
        }
        catch (IllegalArgumentException | NullPointerException _)
        {
            return OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
        }

        Object tokenVersionClaim = jwt.getClaim("tokenVersion");

        if (!(tokenVersionClaim instanceof Integer)
                && !(tokenVersionClaim instanceof Long))
        {
            return OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
        }

        long tokenVersion = ((Number) tokenVersionClaim).longValue();

        Optional<StaffUser> staffUser = staffUserRepository.findById(staffUserId);

        if (staffUser.isEmpty()
                || staffUser.get().getTokenVersion() != tokenVersion)
        {
            return OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
        }

        return OAuth2TokenValidatorResult.success();
    }
}
