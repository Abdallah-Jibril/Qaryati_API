package ps.qaryati.api.visitor.geography.governorate.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.visitor.geography.governorate.domain.Governorate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence operations for governorate records. */
public interface GovernorateRepository extends Repository<Governorate, UUID>
{
    /**
     * Lists governorate records ordered by english name ascending.
     *
     * @return the matching results in response order
     */
    List<Governorate> findAllByOrderByEnglishNameAsc();

    /**
     * Checks whether a governorate record matches the given ID.
     *
     * @param id the identifier of the requested record
     * @return whether the stated condition holds
     */
    boolean existsById(UUID id);

    /**
     * Finds the governorate by ID and locks the row for a write.
     *
     * @param id the identifier of the requested record
     * @return the matching governorate if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Governorate> findLockedById(UUID id);
}
