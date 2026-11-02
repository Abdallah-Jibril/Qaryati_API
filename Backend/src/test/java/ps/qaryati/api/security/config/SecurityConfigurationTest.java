package ps.qaryati.api.security.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityConfigurationTest
{
    private final SecurityConfiguration configuration = new SecurityConfiguration();

    @Test
    void shouldCreateDelegatingPasswordEncoder()
    {
        PasswordEncoder passwordEncoder = configuration.passwordEncoder();
        String encodedPassword = passwordEncoder.encode("SecurePassword123!");

        assertTrue(passwordEncoder.matches("SecurePassword123!", encodedPassword));
        assertFalse(passwordEncoder.matches("WrongPassword123!", encodedPassword));
    }

    @Test
    void shouldDecodeBase64JwtSecretAndRejectShortSecrets()
    {
        byte[] secretBytes = new byte[32];
        String encodedSecret = Base64.getEncoder().encodeToString(secretBytes);

        SecretKey secretKey = configuration.jwtSecretKey(encodedSecret);
        String shortSecret = Base64.getEncoder().encodeToString(new byte[16]);

        assertEquals("HmacSHA256", secretKey.getAlgorithm());
        assertThrows(
                IllegalStateException.class,
                () -> configuration.jwtSecretKey(shortSecret)
        );
    }

    @Test
    void shouldEncodeAndDecodeJwtUsingExpectedIssuer()
    {
        SecretKey secretKey = configuration.jwtSecretKey(
                Base64.getEncoder().encodeToString(new byte[32])
        );
        JwtEncoder jwtEncoder = configuration.jwtEncoder(secretKey);
        JwtTokenVersionValidator validator = mock(JwtTokenVersionValidator.class);
        when(validator.validate(any(Jwt.class)))
                .thenReturn(OAuth2TokenValidatorResult.success());
        JwtDecoder jwtDecoder = configuration.jwtDecoder(secretKey, validator);
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("https://api.qaryati.ps")
                .subject("staff-user-id")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("role", "ADMIN")
                .build();
        String token = jwtEncoder.encode(
                JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(),
                        claims
                )
        ).getTokenValue();

        Jwt decodedJwt = jwtDecoder.decode(token);

        assertEquals("staff-user-id", decodedJwt.getSubject());
        assertEquals("ADMIN", decodedJwt.getClaimAsString("role"));
    }

    @Test
    void shouldMapRoleClaimToSpringSecurityRoleAuthority()
    {
        JwtAuthenticationConverter converter =
                configuration.jwtAuthenticationConverter();
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .claim("role", "ADMIN")
                .build();

        AbstractAuthenticationToken authentication = converter.convert(jwt);

        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")));
    }
}
