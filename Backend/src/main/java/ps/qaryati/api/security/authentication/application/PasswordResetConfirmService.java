package ps.qaryati.api.security.authentication.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.security.authentication.api.dto.ConfirmPasswordResetRequest;
import ps.qaryati.api.security.authentication.domain.PasswordResetCode;
import ps.qaryati.api.security.authentication.domain.PasswordResetCodeStatus;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.PasswordResetCodeRepository;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;

@Service
public class PasswordResetConfirmService
{
    private static final int MAX_PASSWORD_BYTES = 72;

    private final StaffUserRepository staffUserRepository;
    private final PasswordResetCodeRepository passwordResetCodeRepository;
    private final PasswordEncoder passwordEncoder;

    public PasswordResetConfirmService(
            StaffUserRepository staffUserRepository,
            PasswordResetCodeRepository passwordResetCodeRepository,
            PasswordEncoder passwordEncoder
    )
    {
        this.staffUserRepository = staffUserRepository;
        this.passwordResetCodeRepository = passwordResetCodeRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(noRollbackFor = InvalidPasswordResetCodeException.class)
    public void confirmPasswordReset(ConfirmPasswordResetRequest request)
    {
        if (!request.newPassword().equals(request.confirmPassword()))
        {
            throw new PasswordConfirmationMismatchException();
        }

        int passwordBytes = request.newPassword()
                .getBytes(StandardCharsets.UTF_8)
                .length;

        if (passwordBytes > MAX_PASSWORD_BYTES)
        {
            throw new PasswordTooLongException();
        }

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        StaffUser staffUser = staffUserRepository.findByEmail(email)
                .orElseThrow(InvalidPasswordResetCodeException::new);

        PasswordResetCode resetCode = passwordResetCodeRepository
                .findByUserIdAndStatus(
                        staffUser.getId(),
                        PasswordResetCodeStatus.ACTIVE
                )
                .orElseThrow(InvalidPasswordResetCodeException::new);

        Instant now = Instant.now();

        if (!resetCode.isUsableAt(now))
        {
            throw new InvalidPasswordResetCodeException();
        }

        if (!passwordEncoder.matches(request.code(), resetCode.getCodeHash()))
        {
            resetCode.recordFailedVerification(now);
            passwordResetCodeRepository.save(resetCode);

            throw new InvalidPasswordResetCodeException();
        }

        String encodedPassword = passwordEncoder.encode(request.newPassword());

        staffUser.setNewPassword(encodedPassword, now);
        resetCode.markAsUsed(now);

        staffUserRepository.save(staffUser);
        passwordResetCodeRepository.save(resetCode);
    }
}