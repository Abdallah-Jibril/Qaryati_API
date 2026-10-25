package ps.qaryati.api.security.authentication.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtTokenServiceImplTest
{
    @Mock
    private JwtEncoder jwtEncoder;

    @Test
    void shouldGenerateHs256TokenWithStaffIdentityAndRole()
    {
        UUID staffUserId = UUID.randomUUID();
        StaffUser staffUser = new StaffUser(
                UUID.randomUUID(),
                "Abdallah Jibril",
                "admin@qaryati.ps",
                "hashed-password",
                StaffRole.ADMIN
        );

        ReflectionTestUtils.setField(staffUser, "id", staffUserId);

        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(jwt());

        JwtTokenServiceImpl jwtTokenService = new JwtTokenServiceImpl(jwtEncoder);

        String token = jwtTokenService.generateAccessToken(staffUser);

        ArgumentCaptor<JwtEncoderParameters> parametersCaptor =
                ArgumentCaptor.forClass(JwtEncoderParameters.class);

        verify(jwtEncoder).encode(parametersCaptor.capture());

        JwtEncoderParameters parameters = parametersCaptor.getValue();
        JwtClaimsSet claims = parameters.getClaims();

        assertAll(
                () -> assertEquals("encoded-access-token", token),
                () -> assertEquals(
                        "https://api.qaryati.ps",
                        claims.getIssuer().toString()
                ),
                () -> assertEquals(staffUserId.toString(), claims.getSubject()),
                () -> assertEquals("ADMIN", claims.getClaimAsString("role")),
                () -> assertEquals(
                        MacAlgorithm.HS256,
                        parameters.getJwsHeader().getAlgorithm()
                ),
                () -> assertTrue(
                        Duration.between(
                                claims.getIssuedAt(),
                                claims.getExpiresAt()
                        ).equals(Duration.ofHours(8))
                )
        );
    }

    private Jwt jwt()
    {
        Instant issuedAt = Instant.parse("2026-10-25T10:00:00Z");

        return new Jwt(
                "encoded-access-token",
                issuedAt,
                issuedAt.plusSeconds(28_800),
                Map.of("alg", "HS256"),
                Map.of("sub", "staff-user-id")
        );
    }
}
