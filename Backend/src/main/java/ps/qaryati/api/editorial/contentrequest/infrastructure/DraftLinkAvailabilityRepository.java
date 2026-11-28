package ps.qaryati.api.editorial.contentrequest.infrastructure;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import ps.qaryati.api.editorial.contentrequest.domain.VillageContentRequest;
import java.util.*;

/** Read-only, batched eligibility snapshot for EDT-04 hypermedia. */
public interface DraftLinkAvailabilityRepository extends Repository<VillageContentRequest, UUID>
{
    interface Availability
    {
        UUID getRequestId();
        UUID getVillageId();
        long getVersion();
        String getVillageStatus();
        UUID getAppliedChangeId();
        Boolean getDeletable();
    }

    @Query(value = """
            select r.id as "requestId", r.village_id as "villageId", r.version as "version",
                   v.status as "villageStatus", c.id as "appliedChangeId",
                   (r.created_by_staff_id = :owner and r.current_review_cycle = 0
                     and not exists (select 1 from review_cycles rc where rc.request_id = r.id)
                     and not exists (select 1 from content_changes applied
                                     where applied.request_id = r.id and applied.applied_at is not null)) as "deletable"
            from village_content_requests r
            left join villages v on v.id = r.village_id
            left join content_changes c on c.request_id = r.id and c.applied_at is not null
            where r.id in :ids and r.assigned_editor_id = :owner
              and r.status = 'DRAFT' and r.type = 'UPDATE_VILLAGE'
            """, nativeQuery = true)
    List<Availability> findAvailable(@Param("owner") UUID owner, @Param("ids") Collection<UUID> ids);
}
