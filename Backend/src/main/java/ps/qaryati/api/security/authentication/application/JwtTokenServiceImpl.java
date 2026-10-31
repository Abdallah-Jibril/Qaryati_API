package ps.qaryati.api.security.authentication.application;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.time.Duration;
import java.time.Instant;

@Service
public class JwtTokenServiceImpl implements JwtTokenService
{
    private static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofHours(8);

    private final JwtEncoder jwtEncoder;

    public JwtTokenServiceImpl(JwtEncoder jwtEncoder)
    {
        this.jwtEncoder = jwtEncoder;
    }

    @Override
    public String generateAccessToken(StaffUser staffUser)
    {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(ACCESS_TOKEN_LIFETIME);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("https://api.qaryati.ps")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(staffUser.getId().toString())
                .claim("role", staffUser.getRole().name())
                .claim("tokenVersion", staffUser.getTokenVersion())
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256)
                .type("JWT")
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }
}