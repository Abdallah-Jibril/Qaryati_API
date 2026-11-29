package ps.qaryati.api.administration.dashboard.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.alert.domain.SystemAlert;
import ps.qaryati.api.administration.alert.infrastructure.SystemAlertRepository;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionType;
import ps.qaryati.api.contribution.visitorsuggestion.infrastructure.VisitorSuggestionRepository;

/** Reads counts for the administrator’s dashboard and its linked queues. */
@Service
public class AdminDashboardService
{
    private final VisitorSuggestionRepository suggestions;
    private final SystemAlertRepository alerts;

    /**
     * Creates an admin dashboard service with its required collaborators or values.
     *
     * @param suggestions the visitor suggestion repository used by this component
     * @param alerts the system alert repository used by this component
     */
    public AdminDashboardService(VisitorSuggestionRepository suggestions, SystemAlertRepository alerts)
    {
        this.suggestions = suggestions;
        this.alerts = alerts;
    }

    /**
     * Counts village, staff, suggestion, and alert activity for the administrator dashboard.
     *
     * @return the resulting summary
     */
    @Transactional(readOnly = true)
    public Summary getSummary()
    {
        return new Summary(
                suggestions.countByTypeAndStatus(SuggestionType.NEW_VILLAGE, SuggestionStatus.SUBMITTED),
                alerts.countByStatus(SystemAlert.Status.OPEN)
        );
    }

    /**
     * Dashboard counts derived from the current administration data.
     *
     * @param pendingNewVillageSuggestions the pending new village suggestions supplied to this operation
     * @param openSystemAlerts the open system alerts supplied to this operation
     */
    public record Summary(long pendingNewVillageSuggestions, long openSystemAlerts)
    {
    }
}
