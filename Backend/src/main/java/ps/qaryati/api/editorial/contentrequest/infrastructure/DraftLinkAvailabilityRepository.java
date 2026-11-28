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
    }

    @Query("""
            select r.id as requestId, r.villageId as villageId, r.version as version,
                   v.status as villageStatus, c.id as appliedChangeId
            from VillageContentRequest r
            left join Village v on v.id = r.villageId
            left join ContentChange c on c.requestId = r.id and c.appliedAt is not null
            where r.id in :ids and r.assignedEditorId = :owner
              and r.status = 'DRAFT' and r.type = 'UPDATE_VILLAGE'
            """)
    List<Availability> findAvailable(@Param("owner") UUID owner, @Param("ids") Collection<UUID> ids);
}
