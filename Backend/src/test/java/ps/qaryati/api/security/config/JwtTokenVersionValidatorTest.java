package ps.qaryati.api.security.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtTokenVersionValidatorTest
{
    @Test
    void decoderRejectsSignedTokenAfterPasswordReset()
    {
        StaffUserRepository users = mock(StaffUserRepository.class);
        UUID id = UUID.randomUUID();
        StaffUser user = new StaffUser(UUID.randomUUID(), "Editor", "editor@example.com", "hash", StaffRole.EDITOR);
        when(users.findById(id)).thenReturn(Optional.of(user));
        SecurityConfiguration configuration = new SecurityConfiguration();
        var key = configuration.jwtSecretKey(Base64.getEncoder().encodeToString(new byte[32]));
        var decoder = configuration.jwtDecoder(key, new JwtTokenVersionValidator(users));
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("https://api.qaryati.ps")
                .subject(id.toString()).issuedAt(now).expiresAt(now.plusSeconds(300))
                .claim("tokenVersion", 0).build();
        String signed = configuration.jwtEncoder(key).encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        assertEquals(id.toString(), decoder.decode(signed).getSubject());
        user.setNewPassword("new-hash", now);
        assertThrows(JwtException.class, () -> decoder.decode(signed));
    }

    @Test
    void rejectsOldTokenAfterPasswordChangeAndAcceptsNewVersion()
    {
        StaffUserRepository users = mock(StaffUserRepository.class);
        UUID id = UUID.randomUUID();
        StaffUser user = new StaffUser(UUID.randomUUID(), "Editor", "editor@example.com", "hash", StaffRole.EDITOR);
        when(users.findById(id)).thenReturn(Optional.of(user));
        JwtTokenVersionValidator validator = new JwtTokenVersionValidator(users);
        Jwt oldToken = token(id.toString(), 0);
        assertFalse(validator.validate(oldToken).hasErrors());
        user.setNewPassword("new-hash", Instant.now());
        assertTrue(validator.validate(oldToken).hasErrors());
        assertFalse(validator.validate(token(id.toString(), 1)).hasErrors());
    }

    @Test
    void rejectsMalformedSubjectMissingVersionAndUnknownUser()
    {
        StaffUserRepository users = mock(StaffUserRepository.class);
        JwtTokenVersionValidator validator = new JwtTokenVersionValidator(users);
        assertTrue(validator.validate(token("not-a-uuid", 0)).hasErrors());
        Jwt noVersion = Jwt.withTokenValue("token").header("alg", "HS256")
                .subject(UUID.randomUUID().toString()).build();
        assertTrue(validator.validate(noVersion).hasErrors());
        assertTrue(validator.validate(token(UUID.randomUUID().toString(), 0)).hasErrors());
    }

    private Jwt token(String subject, int version)
    {
        return Jwt.withTokenValue("token").header("alg", "HS256")
                .subject(subject).claim("tokenVersion", version).build();
    }
}
