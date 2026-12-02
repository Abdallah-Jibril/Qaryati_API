
package ps.qaryati.api.security.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import ps.qaryati.api.shared.error.SecurityProblemHandler;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

/** Configures staff JWT validation, password hashing, authorization rules, and security errors. */
@Configuration
public class SecurityConfiguration
{
    /**
     * Returns the password encoder for this security.
     *
     * @return the resulting password encoder
     */
    @Bean
    public PasswordEncoder passwordEncoder()
    {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * Decodes the configured key used to sign and verify staff JWTs.
     *
     * @param jwtSecret the JWT secret supplied to this operation
     * @return the resulting secret key
     */
    @Bean
    public SecretKey jwtSecretKey(@Value("${JWT_SECRET}") String jwtSecret)
    {
        byte[] keyBytes = Base64.getDecoder().decode(jwtSecret);

        if (keyBytes.length < 32)
        {
            throw new IllegalStateException(
                    "JWT_SECRET must contain at least 32 bytes."
            );
        }

        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    /**
     * Creates the JWT encoder that signs staff access tokens.
     *
     * @param jwtSecretKey the JWT secret key supplied to this operation
     * @return the resulting JWT encoder
     */
    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey)
    {
        return new NimbusJwtEncoder(
                new ImmutableSecret<>(jwtSecretKey)
        );
    }

    /**
     * Verifies JWT signature, issuer, expiry, and the staff token version.
     *
     * @param jwtSecretKey the JWT secret key supplied to this operation
     * @param tokenVersionValidator the token version validator supplied to this operation
     * @return the resulting JWT decoder
     */
    @Bean
    public JwtDecoder jwtDecoder(
            SecretKey jwtSecretKey,
            JwtTokenVersionValidator tokenVersionValidator
    )
    {
        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        jwtDecoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(
                        JwtValidators.createDefaultWithIssuer(
                                "https://api.qaryati.ps"
                        ),
                        tokenVersionValidator
                )
        );

        return jwtDecoder;
    }

    /**
     * Returns the JWT authentication converter for this security.
     *
     * @return the resulting JWT authentication converter
     */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter()
    {
        JwtGrantedAuthoritiesConverter authoritiesConverter =
                new JwtGrantedAuthoritiesConverter();

        authoritiesConverter.setAuthoritiesClaimName("role");
        authoritiesConverter.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter authenticationConverter =
                new JwtAuthenticationConverter();

        authenticationConverter.setJwtGrantedAuthoritiesConverter(
                authoritiesConverter
        );

        return authenticationConverter;
    }

    /**
     * Sets public routes, required staff roles, and the stateless JWT filter chain.
     *
     * @param http the HTTP supplied to this operation
     * @param jwtAuthenticationConverter the JWT authentication converter supplied to this operation
     * @param securityProblemHandler the security problem handler supplied to this operation
     * @return the resulting security filter chain
     */
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            SecurityProblemHandler securityProblemHandler
    )
    {
        try
        {
            return http
                    .csrf(AbstractHttpConfigurer::disable)
                    .sessionManagement(session -> session
                            .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                    )
                    .exceptionHandling(exceptions -> exceptions
                            .authenticationEntryPoint(securityProblemHandler)
                            .accessDeniedHandler(securityProblemHandler)
                    )
                    .authorizeHttpRequests(authorize -> authorize
                            .requestMatchers(HttpMethod.GET, "/", "/index.html", "/favicon.ico", "/ui/**").permitAll()
                            .requestMatchers(HttpMethod.HEAD, "/", "/index.html", "/favicon.ico", "/ui/**").permitAll()

                            // Public authentication endpoints
                            .requestMatchers(
                                    HttpMethod.POST,
                                    "/api/v1/auth/login",
                                    "/api/v1/auth/password-reset/request",
                                    "/api/v1/auth/password-reset/confirm"
                            ).permitAll()

                            // Public geography endpoints
                            .requestMatchers(
                                    HttpMethod.GET,
                                    "/api/v1/geography/**"
                            ).permitAll()

                            // Allow anonymous visitors to suggest a new village
                            .requestMatchers(
                                    HttpMethod.POST,
                                    "/api/v1/contribution/visitor-suggestions/new-village"
                            ).permitAll()

                            // Allow anonymous visitors to suggest village corrections
                            .requestMatchers(
                                    HttpMethod.POST,
                                    "/api/v1/contribution/visitor-suggestions/correction"
                            ).permitAll()

                            // Admin endpoints
                            .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")

                            // Editor endpoints
                            .requestMatchers("/api/v1/editor/**").hasRole("EDITOR")

                            // Revisor endpoints
                            .requestMatchers("/api/v1/revisor/**").hasRole("REVISOR")

                            // Audit logs are shared by staff roles.
                            .requestMatchers("/api/v1/audit-logs/**").hasAnyRole("ADMIN", "EDITOR", "REVISOR")

                            // All remaining endpoints require authentication

                            .anyRequest().authenticated()
                    )
                    .oauth2ResourceServer(resourceServer -> resourceServer
                            .authenticationEntryPoint(securityProblemHandler)
                            .accessDeniedHandler(securityProblemHandler)
                            .jwt(jwt -> jwt.jwtAuthenticationConverter(
                                    jwtAuthenticationConverter
                            ))
                    )
                    .build();
        }
        catch (Exception exception)
        {
            throw new IllegalStateException(
                    "Failed to configure Spring Security.",
                    exception
            );
        }
    }
}
