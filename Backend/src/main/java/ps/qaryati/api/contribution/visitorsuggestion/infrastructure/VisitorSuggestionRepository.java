package ps.qaryati.api.contribution.visitorsuggestion.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionType;
import ps.qaryati.api.contribution.visitorsuggestion.domain.VisitorSuggestion;

import java.util.Optional;
import java.util.UUID;

/** Persistence operations for visitor suggestion records. */
public interface VisitorSuggestionRepository
        extends JpaRepository<VisitorSuggestion, UUID> {

    /**
     * Finds visitor suggestion records matching type and status.
     *
     * @param type the type supplied to this operation
     * @param status the status used for validation or filtering
     * @param pageable the page bounds and ordering
     * @return the requested page and its pagination totals
     */
    Page<VisitorSuggestion> findByTypeAndStatus(SuggestionType type, SuggestionStatus status, Pageable pageable);

    /**
     * Counts visitor suggestion records with the given type and status.
     *
     * @param type the type supplied to this operation
     * @param status the status used for validation or filtering
     * @return the computed numeric value
     */
    long countByTypeAndStatus(SuggestionType type, SuggestionStatus status);

    /**
     * Finds visitor suggestion records matching ID and type.
     *
     * @param id the identifier of the requested record
     * @param type the type supplied to this operation
     * @return the matching visitor suggestion if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<VisitorSuggestion> findLockedByIdAndType(UUID id, SuggestionType type);
}
