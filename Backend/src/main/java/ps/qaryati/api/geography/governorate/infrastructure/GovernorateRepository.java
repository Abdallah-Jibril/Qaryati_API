package ps.qaryati.api.geography.governorate.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.governorate.domain.Governorate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GovernorateRepository extends Repository<Governorate, UUID>
{
    List<Governorate> findAllByOrderByEnglishNameAsc();

    boolean existsById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Governorate> findLockedById(UUID id);
}
