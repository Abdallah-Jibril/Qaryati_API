package ps.qaryati.api.security.authentication.infrastructure;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.util.Objects;

/** Defines how the application handles password setup email sender. */
@Service
public class PasswordSetupEmailSender
{
    private final JavaMailSender mailSender;
    private final String senderEmail;

    /**
     * Creates a password setup email sender with its required collaborators or values.
     *
     * @param mailSender the mail sender supplied to this operation
     * @param senderEmail the sender email supplied to this operation
     */
    public PasswordSetupEmailSender(
            JavaMailSender mailSender,
            @Value("${MAIL_USERNAME:}") String senderEmail
    )
    {
        this.mailSender = mailSender;
        this.senderEmail = senderEmail;
    }

    /**
     * Sends the verification code and expiry instructions to the staff email address.
     *
     * @param recipientEmail the recipient email supplied to this operation
     * @param code the code that identifies or verifies the record
     */
    public void sendPasswordSetupCode(String recipientEmail, String code)
    {
        Objects.requireNonNull(recipientEmail, "recipientEmail must not be null");
        Objects.requireNonNull(code, "code must not be null");

        if (senderEmail.isBlank())
        {
            throw new IllegalStateException("Mail sender is not configured");
        }

        if (!code.matches("\\d{6}"))
        {
            throw new IllegalArgumentException(
                    "Verification code must contain 6 digits"
            );
        }

        try
        {
            MimeMessage message = mailSender.createMimeMessage();

            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    false,
                    "UTF-8"
            );

            helper.setFrom(senderEmail);
            helper.setTo(recipientEmail);
            helper.setSubject("Qaryati | Set or reset your password");
            helper.setText(buildEmailContent(code), true);

            mailSender.send(message);
        }
        catch (MessagingException exception)
        {
            throw new MailSendException(
                    "Could not prepare password setup email",
                    exception
            );
        }
    }

    /**
     * Builds the email content for the password setup email.
     *
     * @param code the code that identifies or verifies the record
     * @return the build email content value
     */
    private String buildEmailContent(String code)
    {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin: 0; padding: 24px; background-color: #f5f2e9;
                             font-family: Arial, sans-serif; color: #243629;">

                    <div style="max-width: 560px; margin: auto; background: #ffffff;
                                border-radius: 12px; padding: 32px;">

                        <h1 style="color: #3e5e3b; margin-top: 0;">Qaryati | قريتي</h1>

                        <p style="color: #6b705c;">
                            Connecting Palestinian villages and their stories
                        </p>

                        <h2>Set or reset your password</h2>

                        <p>
                            Use the verification code below to set or reset your password:
                        </p>

                        <p style="font-size: 32px; font-weight: bold;
                                  letter-spacing: 6px; color: #3e5e3b;">
                            %s
                        </p>

                        <p>
                            The code expires 20 minutes after it is created.
                            Do not share it with anyone.
                        </p>

                        <p style="border-top: 1px solid #e3e7dc; padding-top: 16px;
                                  color: #6b705c; font-size: 13px;">
                            If you did not expect this email, please contact your
                            Qaryati administrator.
                        </p>

                    </div>
                </body>
                </html>
                """.formatted(code);
    }
}
