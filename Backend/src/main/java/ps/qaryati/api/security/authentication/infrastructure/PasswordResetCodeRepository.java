package ps.qaryati.api.security.authentication.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.security.authentication.domain.PasswordResetCode;
import ps.qaryati.api.security.authentication.domain.PasswordResetCodeStatus;

import java.util.Optional;
import java.util.UUID;

public interface PasswordResetCodeRepository
        extends Repository<PasswordResetCode, UUID>
{
    PasswordResetCode save(PasswordResetCode passwordResetCode);

    Optional<PasswordResetCode> findById(UUID id);

    Optional<PasswordResetCode> findByUserIdAndStatus(
            UUID userId,
            PasswordResetCodeStatus status
    );
}