package ps.qaryati.api.security.authentication.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Base64;

/** Defines how the application handles password setup encryption configuration. */
@Configuration
public class PasswordSetupEncryptionConfiguration
{
    /**
     * Creates the code cipher using the configured encryption key.
     *
     * @param encodedKey the encoded key supplied to this operation
     * @return the resulting password setup code cipher
     */
    @Bean
    @ConditionalOnProperty(name = "PASSWORD_SETUP_ENCRYPTION_KEY")
    public PasswordSetupCodeCipher passwordSetupCodeCipher(
            @Value("${PASSWORD_SETUP_ENCRYPTION_KEY}") String encodedKey
    )
    {
        byte[] keyBytes = Base64.getDecoder().decode(encodedKey);

        return new PasswordSetupCodeCipher(keyBytes);
    }
}