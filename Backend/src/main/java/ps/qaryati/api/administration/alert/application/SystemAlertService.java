package ps.qaryati.api.administration.alert.application;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.alert.api.dto.SystemAlertPageResponse;
import ps.qaryati.api.administration.alert.api.dto.SystemAlertSearchRequest;
import ps.qaryati.api.administration.alert.api.dto.SystemAlertStatusResponse;
import ps.qaryati.api.administration.alert.api.dto.UpdateSystemAlertStatusRequest;
import ps.qaryati.api.administration.alert.domain.SystemAlert;
import ps.qaryati.api.administration.alert.infrastructure.SystemAlertRepository;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Applies the workflow rules for system alert. */
@Service
public class SystemAlertService
{
    private static final String STATUS_FIELD = "status";

    private final SystemAlertRepository alerts;
    private final AuditLogWriter audit;

    /**
     * Creates a system alert service with its required collaborators or values.
     *
     * @param alerts the system alert repository used by this component
     * @param audit the audit log writer used by this component
     */
    public SystemAlertService(SystemAlertRepository alerts, AuditLogWriter audit)
    {
        this.alerts = alerts;
        this.audit = audit;
    }

    /**
     * Lists matching system alert records for the request.
     *
     * @param request the request values validated before applying the operation
     * @param alertsPath the alerts path supplied to this operation
     * @return the requested page and its pagination totals
     */
    public Page<SystemAlertPageResponse.Item> list(SystemAlertSearchRequest request, String alertsPath)
    {
        PageRequest page = PageRequest.of(request.page(), request.size(), Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return alerts.findAll(matching(request), page).map(alert -> toItem(alert, alertsPath));
    }

    /**
     * Updates the status with the supplied values.
     *
     * @param adminId the administrator who initiated the operation
     * @param alertId the system alert ID
     * @param request the request values validated before applying the operation
     * @param correlationId the correlation identifier for tracing the request
     * @param alertsPath the alerts path supplied to this operation
     * @return the resulting system alert status response
     */
    @Transactional
    public SystemAlertStatusResponse updateStatus(UUID adminId, UUID alertId, UpdateSystemAlertStatusRequest request,
                                                 String correlationId, String alertsPath)
    {
        SystemAlert alert = alerts.findLockedById(alertId).orElseThrow(SystemAlertNotFoundException::new);
        SystemAlert.Status previous = alert.getStatus();
        alert.updateStatus(request.status(), adminId, Instant.now(), request.resolutionAction(), request.resolutionNote());

        UUID userId = alert.getTarget().getId();
        Map<String, Object> after = new LinkedHashMap<>();
        after.put(STATUS_FIELD, alert.getStatus());
        boolean closed = alert.getStatus() == SystemAlert.Status.CLOSED;
        if (closed)
        {
            after.put("resolutionAction", alert.getResolutionAction());
            after.put("resolutionNote", alert.getResolutionNote());
        }
        String action = closed ? "SYSTEM_ALERT_CLOSED" : "SYSTEM_ALERT_REVIEWED";
        audit.write(new AuditContext(adminId, StaffRole.ADMIN, userId, null, null, correlationId),
                new AuditEvent(action, "SYSTEM_ALERT", alertId, action),
                Map.of(STATUS_FIELD, previous), after);

        Map<String, ApiLink> links = itemLinks(alert, alertsPath);
        links.put("alerts", new ApiLink(alertsPath + "?userId=" + userId, "GET"));
        return new SystemAlertStatusResponse(alertId, userId, previous, alert.getStatus(),
                alert.getReviewedByAdminId(), alert.getReviewedAt(), alert.getClosedAt(),
                alert.getResolutionAction(), alert.getResolutionNote(), links);
    }

    /**
     * Records account lock for the system alert.
     *
     * @param user the user supplied to this operation
     * @param correlationId the correlation identifier for tracing the request
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordAccountLock(StaffUser user, String correlationId)
    {
        alerts.save(SystemAlert.accountLocked(user));
        audit.write(
                AuditContext.system(user.getId(), correlationId),
                new AuditEvent("STAFF_ACCOUNT_LOCKED", "STAFF_USER", user.getId(), "ACCOUNT_LOCKED"),
                Map.of("locked", false),
                Map.of("locked", true, "failedLoginAttempts", user.getFailedLoginAttempts())
        );
    }

    /**
     * Builds database predicates for the supplied alert filters.
     *
     * @param request the request values validated before applying the operation
     * @return the resulting specification
     */
    private Specification<SystemAlert> matching(SystemAlertSearchRequest request)
    {
        return (root, query, criteria) ->
        {
            List<Predicate> filters = new ArrayList<>();
            if (request.type() != null)
            {
                filters.add(criteria.equal(root.get("type"), request.type()));
            }
            if (request.status() != null)
            {
                filters.add(criteria.equal(root.get(STATUS_FIELD), request.status()));
            }
            if (request.userId() != null)
            {
                filters.add(criteria.equal(root.get("target").get("id"), request.userId()));
            }
            return criteria.and(filters.toArray(Predicate[]::new));
        };
    }

    /**
     * Maps the supplied system alert data to item form.
     *
     * @param alert the alert supplied to this operation
     * @param alertsPath the alerts path supplied to this operation
     * @return the resulting item
     */
    private SystemAlertPageResponse.Item toItem(SystemAlert alert, String alertsPath)
    {
        return new SystemAlertPageResponse.Item(
                alert.getId(), alert.getTarget().getId(), alert.getType(), alert.getStatus(),
                alert.getSeverity(), alert.getTriggerCount(), alert.getCreatedAt(), itemLinks(alert, alertsPath)
        );
    }

    /**
     * Builds navigation links for the system alert response.
     *
     * @param alert the alert supplied to this operation
     * @param alertsPath the alerts path supplied to this operation
     * @return the applicable relative navigation link or links
     */
    private Map<String, ApiLink> itemLinks(SystemAlert alert, String alertsPath)
    {
        StaffUser target = alert.getTarget();
        String staffUserPath = "/api/v1/admin/users/" + target.getId();
        Map<String, ApiLink> links = new LinkedHashMap<>();
        links.put("staffUser", new ApiLink(staffUserPath, "GET"));
        if (alert.getStatus() != SystemAlert.Status.CLOSED)
        {
            links.put("updateStatus", new ApiLink(alertsPath + "/" + alert.getId() + "/status", "PATCH"));
            if (alert.getType() == SystemAlert.Type.ACCOUNT_LOCKED && target.isLocked())
            {
                links.put("unlock", new ApiLink(staffUserPath + "/unlock", "PATCH"));
            }
        }
        return links;
    }
}
