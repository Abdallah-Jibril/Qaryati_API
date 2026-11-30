package ps.qaryati.api.audit.savedview.application;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.savedview.api.dto.AuditLogSavedViewListResponse;
import ps.qaryati.api.audit.savedview.api.dto.AuditLogSavedViewFilters;
import ps.qaryati.api.audit.savedview.api.dto.AuditLogSavedViewResponse;
import ps.qaryati.api.audit.savedview.api.dto.SaveAuditLogViewRequest;
import ps.qaryati.api.audit.savedview.domain.AuditLogSavedView;
import ps.qaryati.api.audit.savedview.infrastructure.AuditLogSavedViewRepository;

import java.util.UUID;

/** Creates, lists, and updates audit-log saved views within one Revisor's ownership boundary. */
@Service
@RequiredArgsConstructor
public class AuditLogSavedViewService
{
    private final AuditLogSavedViewRepository views;

    @Transactional(readOnly = true)
    public AuditLogSavedViewListResponse list(UUID revisorId)
    {
        return new AuditLogSavedViewListResponse(views.findAllByOwnerRevisorIdOrderByNameAscIdAsc(revisorId)
                .stream().map(AuditLogSavedViewService::response).toList());
    }

    @Transactional
    public AuditLogSavedViewResponse create(UUID revisorId, SaveAuditLogViewRequest request)
    {
        if (views.existsByOwnerRevisorIdAndNameIgnoreCase(revisorId, request.name()))
            throw AuditLogSavedViewException.duplicateName();
        var filters = request.filters();
        return persist(new AuditLogSavedView(revisorId, request.name(), filters.action(), filters.villageId(),
                filters.from(), filters.to()));
    }

    @Transactional
    public AuditLogSavedViewResponse update(UUID revisorId, UUID viewId, SaveAuditLogViewRequest request)
    {
        var view = views.findLockedByIdAndOwnerRevisorId(viewId, revisorId)
                .orElseThrow(AuditLogSavedViewException::notFound);
        if (views.existsByOwnerRevisorIdAndNameIgnoreCaseAndIdNot(revisorId, request.name(), viewId))
            throw AuditLogSavedViewException.duplicateName();
        var filters = request.filters();
        view.update(request.name(), filters.action(), filters.villageId(), filters.from(), filters.to());
        return persist(view);
    }

    private AuditLogSavedViewResponse persist(AuditLogSavedView view)
    {
        try
        {
            return response(views.saveAndFlush(view));
        }
        catch (DataIntegrityViolationException _)
        {
            throw AuditLogSavedViewException.duplicateName();
        }
    }

    private static AuditLogSavedViewResponse response(AuditLogSavedView view)
    {
        var filters = new AuditLogSavedViewFilters(view.getAction(), view.getVillageId(), view.getFrom(), view.getTo());
        return new AuditLogSavedViewResponse(view.getId(), view.getName(), filters,
                view.getCreatedAt(), view.getUpdatedAt());
    }
}
