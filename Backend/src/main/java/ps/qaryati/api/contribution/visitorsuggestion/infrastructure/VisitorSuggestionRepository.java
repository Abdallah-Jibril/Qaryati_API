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

public interface VisitorSuggestionRepository
        extends JpaRepository<VisitorSuggestion, UUID> {

    Page<VisitorSuggestion> findByTypeAndStatus(SuggestionType type, SuggestionStatus status, Pageable pageable);

    long countByTypeAndStatus(SuggestionType type, SuggestionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<VisitorSuggestion> findLockedByIdAndType(UUID id, SuggestionType type);
}
