package ps.qaryati.api.security.authentication.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.security.authentication.domain.PasswordResetCode;
import ps.qaryati.api.security.authentication.domain.PasswordSetupEmailJob;
import ps.qaryati.api.security.authentication.infrastructure.PasswordResetCodeRepository;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailJobRepository;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;

@Service
@ConditionalOnProperty(name = "PASSWORD_SETUP_ENCRYPTION_KEY")
public class PasswordSetupServiceImpl implements PasswordSetupService
{
    private final SecureRandom secureRandom = new SecureRandom();

    private final PasswordResetCodeRepository passwordResetCodeRepository;
    private final PasswordSetupEmailJobRepository emailJobRepository;
    private final PasswordSetupCodeCipher codeCipher;
    private final PasswordEncoder passwordEncoder;

    public PasswordSetupServiceImpl(
            PasswordResetCodeRepository passwordResetCodeRepository,
            PasswordSetupEmailJobRepository emailJobRepository,
            PasswordSetupCodeCipher codeCipher,
            PasswordEncoder passwordEncoder
    )
    {
        this.passwordResetCodeRepository = passwordResetCodeRepository;
        this.emailJobRepository = emailJobRepository;
        this.codeCipher = codeCipher;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void scheduleInitialPasswordSetup(UUID staffUserId)
    {
        Instant now = Instant.now();

        String code = generateVerificationCode();
        String codeHash = passwordEncoder.encode(code);

        PasswordResetCode resetCode = new PasswordResetCode(
                staffUserId,
                codeHash,
                now.plus(20, ChronoUnit.MINUTES)
        );

        PasswordResetCode savedResetCode =
                passwordResetCodeRepository.save(resetCode);

        PasswordSetupCodeCipher.EncryptedCode encryptedCode =
                codeCipher.encrypt(code);

        PasswordSetupEmailJob emailJob = new PasswordSetupEmailJob(
                savedResetCode.getId(),
                encryptedCode.ciphertext(),
                encryptedCode.nonce(),
                now
        );

        emailJobRepository.save(emailJob);
    }

    private String generateVerificationCode()
    {
        int code = secureRandom.nextInt(1_000_000);

        return String.format(Locale.ROOT, "%06d", code);
    }
}