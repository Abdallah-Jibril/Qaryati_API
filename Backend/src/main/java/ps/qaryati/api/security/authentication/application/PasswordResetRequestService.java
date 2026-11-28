package ps.qaryati.api.security.authentication.application;

import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.security.authentication.domain.PasswordResetCode;
import ps.qaryati.api.security.authentication.domain.PasswordResetCodeStatus;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.PasswordResetCodeRepository;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;

@Service
public class PasswordResetRequestService
{
    private static final long RESEND_DELAY_MINUTES = 2;

    private final StaffUserRepository staffUserRepository;
    private final PasswordResetCodeRepository resetCodeRepository;
    private final PasswordSetupService passwordSetupService;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogWriter audit;

    public PasswordResetRequestService(
            StaffUserRepository staffUserRepository,
            PasswordResetCodeRepository resetCodeRepository,
            PasswordSetupService passwordSetupService,
            PasswordEncoder passwordEncoder,
            AuditLogWriter audit
    )
    {
        this.staffUserRepository = staffUserRepository;
        this.resetCodeRepository = resetCodeRepository;
        this.passwordSetupService = passwordSetupService;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    @Transactional
    public void requestPasswordReset(String email, String correlationId)
    {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        Optional<StaffUser> staffUser = staffUserRepository.findByEmail(normalizedEmail);

        if (staffUser.isEmpty() || !staffUser.get().isActive())
        {
            performDummyHash();
            return;
        }

        StaffUser user = staffUser.get();
        Instant now = Instant.now();
        Optional<PasswordResetCode> latestCode = resetCodeRepository
                .findFirstByUserIdOrderByCreatedAtDesc(user.getId());

        if (latestCode.isPresent()
                && now.isBefore(latestCode.get().getCreatedAt().plus(RESEND_DELAY_MINUTES, ChronoUnit.MINUTES)))
        {
            performDummyHash();
            return;
        }

        Optional<PasswordResetCode> activeCode = resetCodeRepository
                .findByUserIdAndStatus(user.getId(), PasswordResetCodeStatus.ACTIVE);

        if (activeCode.isPresent())
        {
            activeCode.get().revoke(now);
            resetCodeRepository.save(activeCode.get());
            resetCodeRepository.flush();
        }

        passwordSetupService.scheduleInitialPasswordSetup(user.getId());
        audit.write(AuditContext.system(user.getId(), correlationId),
                new AuditEvent("PASSWORD_RESET_REQUESTED", "STAFF_USER", user.getId(), "RESET_CODE_SCHEDULED"),
                null, null);
    }

    private void performDummyHash()
    {
        // Approximate the hashing work performed when a reset code is issued.
        passwordEncoder.encode("000000");
    }
}
