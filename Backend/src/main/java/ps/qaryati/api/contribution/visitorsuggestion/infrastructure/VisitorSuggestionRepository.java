package ps.qaryati.api.contribution.visitorsuggestion.infrastructure;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionType;
import ps.qaryati.api.contribution.visitorsuggestion.domain.VisitorSuggestion;

import java.util.UUID;

public interface VisitorSuggestionRepository
        extends JpaRepository<VisitorSuggestion, UUID> {

    Page<VisitorSuggestion> findByTypeAndStatus(SuggestionType type, SuggestionStatus status, Pageable pageable);
}
