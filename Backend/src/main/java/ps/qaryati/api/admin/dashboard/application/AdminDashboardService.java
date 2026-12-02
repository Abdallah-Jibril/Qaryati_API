package ps.qaryati.api.admin.dashboard.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.admin.staffuser.infrastructure.StaffUserSearchRepository;
import ps.qaryati.api.admin.systemalert.domain.SystemAlert;
import ps.qaryati.api.admin.systemalert.infrastructure.SystemAlertRepository;
import ps.qaryati.api.visitor.contribution.domain.SuggestionStatus;
import ps.qaryati.api.visitor.contribution.domain.SuggestionType;
import ps.qaryati.api.visitor.contribution.infrastructure.VisitorSuggestionRepository;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.visitor.geography.village.domain.Village;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;

/** Reads counts for the administrator’s dashboard and its linked queues. */
@Service
public class AdminDashboardService
{
    private final VisitorSuggestionRepository suggestions;
    private final SystemAlertRepository alerts;
    private final VillageRepository villages;
    private final StaffUserSearchRepository staff;

    /**
     * Creates an admin dashboard service with its required collaborators or values.
     *
     * @param suggestions the visitor suggestion repository used by this component
     * @param alerts the system alert repository used by this component
     * @param villages the public catalog repository
     * @param staff the staff account repository
     */
    public AdminDashboardService(VisitorSuggestionRepository suggestions, SystemAlertRepository alerts,
                                 VillageRepository villages, StaffUserSearchRepository staff)
    {
        this.suggestions = suggestions;
        this.alerts = alerts;
        this.villages = villages;
        this.staff = staff;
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
                alerts.countByStatus(SystemAlert.Status.OPEN),
                villages.countByStatus(Village.AdministrativeStatus.PUBLISHED.name()),
                staff.countByAccountStatus(AccountStatus.ACTIVE)
        );
    }

    /**
     * Dashboard counts derived from the current administration data.
     *
     * @param pendingNewVillageSuggestions the pending new village suggestions supplied to this operation
     * @param openSystemAlerts the open system alerts supplied to this operation
     * @param publishedVillages the number of published villages
     * @param activeStaff the number of staff accounts with active status
     */
    public record Summary(long pendingNewVillageSuggestions, long openSystemAlerts, long publishedVillages, long activeStaff)
    {
    }
}
