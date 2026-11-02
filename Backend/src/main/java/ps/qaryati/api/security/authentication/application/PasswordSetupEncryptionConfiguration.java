package ps.qaryati.api.security.authentication.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Base64;

@Configuration
public class PasswordSetupEncryptionConfiguration
{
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