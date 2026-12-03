package ps.qaryati.api.security.authentication.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailSender;

import java.time.Instant;
import java.util.Optional;

/** Claims password setup jobs on an instance configured to deliver email. */
@Service
@EnableScheduling
@ConditionalOnProperty(name = "PASSWORD_SETUP_ENCRYPTION_KEY")
@ConditionalOnBooleanProperty(name = "qaryati.password-email.worker-enabled", matchIfMissing = true)
public class PasswordSetupEmailWorker
{
    private static final Logger LOGGER =
            LoggerFactory.getLogger(PasswordSetupEmailWorker.class);

    private final PasswordSetupEmailJobClaimService jobService;
    private final PasswordSetupCodeCipher codeCipher;
    private final PasswordSetupEmailSender emailSender;

    /**
     * Creates a password setup email worker with its required collaborators or values.
     *
     * @param jobService the password setup email job claim service used by this component
     * @param codeCipher the code cipher supplied to this operation
     * @param emailSender the email sender supplied to this operation
     */
    public PasswordSetupEmailWorker(
            PasswordSetupEmailJobClaimService jobService,
            PasswordSetupCodeCipher codeCipher,
            PasswordSetupEmailSender emailSender
    )
    {
        this.jobService = jobService;
        this.codeCipher = codeCipher;
        this.emailSender = emailSender;
    }

    /** Processes one available email job and records its delivery outcome. */
    @Scheduled(fixedDelay = 5000)
    public void processNext()
    {
        Optional<PasswordSetupEmailJobClaimService.ClaimedEmailJob> result =
                jobService.claimNext();

        if (result.isEmpty())
        {
            return;
        }

        PasswordSetupEmailJobClaimService.ClaimedEmailJob job = result.get();

        if (!Instant.now().isBefore(job.expiresAt()))
        {
            jobService.markSendFailure(
                    job.jobId(),
                    job.attemptNumber(),
                    false
            );
            return;
        }

        try
        {
            String code = codeCipher.decrypt(
                    job.encryptedCode(),
                    job.encryptionNonce()
            );

            emailSender.sendPasswordSetupCode(
                    job.recipientEmail(),
                    code
            );
        }
        catch (MailAuthenticationException _)
        {
            LOGGER.error(
                    "Password setup email authentication failed: jobId={}, attempt={}",
                    job.jobId(),
                    job.attemptNumber()
            );

            jobService.markSendFailure(
                    job.jobId(),
                    job.attemptNumber(),
                    false
            );
            return;
        }
        catch (MailException _)
        {
            LOGGER.warn(
                    "Password setup email sending failed: jobId={}, attempt={}",
                    job.jobId(),
                    job.attemptNumber()
            );

            jobService.markSendFailure(
                    job.jobId(),
                    job.attemptNumber(),
                    true
            );
            return;
        }
        catch (RuntimeException _)
        {
            LOGGER.error(
                    "Password setup email processing failed: jobId={}, attempt={}",
                    job.jobId(),
                    job.attemptNumber()
            );

            jobService.markSendFailure(
                    job.jobId(),
                    job.attemptNumber(),
                    false
            );
            return;
        }

        jobService.markSent(job.jobId(), job.attemptNumber());

        LOGGER.info(
                "Password setup email accepted by mail server: jobId={}, attempt={}",
                job.jobId(),
                job.attemptNumber()
        );
    }
}
