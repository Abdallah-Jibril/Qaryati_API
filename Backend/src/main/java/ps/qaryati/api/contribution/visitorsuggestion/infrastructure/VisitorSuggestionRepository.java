package ps.qaryati.api.contribution.visitorsuggestion.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import ps.qaryati.api.contribution.visitorsuggestion.domain.VisitorSuggestion;

import java.util.UUID;

public interface VisitorSuggestionRepository
        extends JpaRepository<VisitorSuggestion, UUID> {
}