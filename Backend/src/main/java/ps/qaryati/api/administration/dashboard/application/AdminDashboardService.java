package ps.qaryati.api.administration.dashboard.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.alert.domain.SystemAlert;
import ps.qaryati.api.administration.alert.infrastructure.SystemAlertRepository;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionType;
import ps.qaryati.api.contribution.visitorsuggestion.infrastructure.VisitorSuggestionRepository;

@Service
public class AdminDashboardService
{
    private final VisitorSuggestionRepository suggestions;
    private final SystemAlertRepository alerts;

    public AdminDashboardService(VisitorSuggestionRepository suggestions, SystemAlertRepository alerts)
    {
        this.suggestions = suggestions;
        this.alerts = alerts;
    }

    @Transactional(readOnly = true)
    public Summary getSummary()
    {
        return new Summary(
                suggestions.countByTypeAndStatus(SuggestionType.NEW_VILLAGE, SuggestionStatus.SUBMITTED),
                alerts.countByStatus(SystemAlert.Status.OPEN)
        );
    }

    public record Summary(long pendingNewVillageSuggestions, long openSystemAlerts)
    {
    }
}
