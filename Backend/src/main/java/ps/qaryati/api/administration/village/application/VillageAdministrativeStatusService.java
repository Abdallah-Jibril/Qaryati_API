package ps.qaryati.api.administration.village.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.village.api.dto.UpdateVillageAdministrativeStatusRequest;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.audit.domain.AuditLog;
import ps.qaryati.api.audit.infrastructure.AuditLogRepository;
import ps.qaryati.api.geography.village.domain.Village;
import ps.qaryati.api.geography.village.domain.Village.AdministrativeStatus;
import ps.qaryati.api.geography.village.infrastructure.VillageRepository;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static ps.qaryati.api.administration.village.application.VillageAdministrativeStatusException.Failure.INVALID_TRANSITION;
import static ps.qaryati.api.administration.village.application.VillageAdministrativeStatusException.Failure.NOT_FOUND;
import static ps.qaryati.api.administration.village.application.VillageAdministrativeStatusException.Failure.RESTORE_HISTORY_UNAVAILABLE;
import static ps.qaryati.api.geography.village.domain.Village.AdministrativeStatus.ARCHIVED;
import static ps.qaryati.api.geography.village.domain.Village.AdministrativeStatus.DRAFT;
import static ps.qaryati.api.geography.village.domain.Village.AdministrativeStatus.PUBLISHED;

@Service
@RequiredArgsConstructor
public class VillageAdministrativeStatusService
{
    private static final String STATUS = "status";
    private static final String ARCHIVE_EVENT = "VILLAGE_ARCHIVED";
    private static final String RESTORE_EVENT = "VILLAGE_RESTORED";

    private final VillageRepository villages;
    private final AuditLogRepository auditLogs;
    private final AuditLogWriter audit;
    private final ObjectMapper json;

    @Transactional
    public StatusChange update(UUID adminId, UUID villageId, UpdateVillageAdministrativeStatusRequest request,
                               String correlationId)
    {
        Village village = villages.findLockedById(villageId)
                .orElseThrow(() -> new VillageAdministrativeStatusException(NOT_FOUND));
        String previous = village.getStatus();
        AdministrativeStatus target = request.status();
        validateTransition(villageId, previous, target);
        village.updateAdministrativeStatus(target);

        String event = target == ARCHIVED ? ARCHIVE_EVENT : RESTORE_EVENT;
        audit.write(new AuditContext(adminId, StaffRole.ADMIN, null, villageId, null, correlationId),
                new AuditEvent(event, "VILLAGE", villageId, event),
                Map.of(STATUS, previous), Map.of(STATUS, target.name(), "reason", request.reason().strip()));

        return new StatusChange(previous, target);
    }

    private void validateTransition(UUID villageId, String previous, AdministrativeStatus target)
    {
        if (target == ARCHIVED)
        {
            if (!isArchivable(previous))
            {
                throw new VillageAdministrativeStatusException(INVALID_TRANSITION);
            }
            return;
        }

        if (!ARCHIVED.name().equals(previous))
        {
            throw new VillageAdministrativeStatusException(INVALID_TRANSITION);
        }

        String restoreStatus = auditLogs.findLatestVillageEvent(villageId, List.of(ARCHIVE_EVENT, RESTORE_EVENT))
                .filter(log -> ARCHIVE_EVENT.equals(log.getAction()))
                .map(AuditLog::getBeforeData)
                .map(before -> json.readTree(before).path(STATUS).asString())
                .filter(VillageAdministrativeStatusService::isArchivable)
                .orElseThrow(() -> new VillageAdministrativeStatusException(RESTORE_HISTORY_UNAVAILABLE));
        if (!target.name().equals(restoreStatus))
        {
            throw new VillageAdministrativeStatusException(INVALID_TRANSITION);
        }
    }

    private static boolean isArchivable(String status)
    {
        return DRAFT.name().equals(status) || PUBLISHED.name().equals(status);
    }

    public record StatusChange(String previousStatus, AdministrativeStatus currentStatus) {}
}
