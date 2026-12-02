package ps.qaryati.api.editor.villagedraft.infrastructure;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import ps.qaryati.api.editor.villagedraft.domain.VillageContentRequest;
import java.util.*;

/** Read-only, batched eligibility snapshot for EDT-04 hypermedia. */
public interface DraftLinkAvailabilityRepository extends Repository<VillageContentRequest, UUID>
{
    /** Read projection of the state required to build editor links. */
    interface Availability
    {
        /**
         * Returns the request ID for the availability.
         *
         * @return the identifier of the selected or created record
         */
        UUID getRequestId();
        /**
         * Returns the village ID for the availability.
         *
         * @return the identifier of the selected or created record
         */
        UUID getVillageId();
        /**
         * Returns the version for the availability.
         *
         * @return the computed numeric value
         */
        long getVersion();
        String getRequestStatus();
        /**
         * Returns the village status for the availability.
         *
         * @return the village status value
         */
        String getVillageStatus();
        /**
         * Returns the applied change ID for the availability.
         *
         * @return the identifier of the selected or created record
         */
        UUID getAppliedChangeId();
        /**
         * Returns the deletable for the availability.
         *
         * @return whether the stated condition holds
         */
        Boolean getDeletable();
        /** Indicates whether the draft meets the data checks for showing the submit link. */
        Boolean getSubmittable();
    }

    /**
     * Finds available for the draft link availability operation.
     *
     * @param owner the editor who owns the request
     * @param ids the IDs included in this operation
     * @return the matching results in response order
     */
    @Query(value = """
            select r.id as "requestId", r.village_id as "villageId", r.version as "version",
                   r.status as "requestStatus",
                   v.status as "villageStatus", c.id as "appliedChangeId",
                   (r.created_by_staff_id = :owner and r.current_review_cycle = 0
                     and not exists (select 1 from review_cycles rc where rc.request_id = r.id)
                     and not exists (select 1 from content_changes applied
                                     where applied.request_id = r.id and applied.applied_at is not null)) as "deletable",
                   (exists (select 1 from content_changes proposed where proposed.request_id = r.id)
                     and not exists (select 1 from content_changes missing
                                     where missing.request_id = r.id
                                       and not exists (select 1 from source_citations sc
                                                       where sc.content_change_id = missing.id))
                     and not exists (select 1 from content_changes applied
                                     where applied.request_id = r.id and applied.applied_at is not null)) as "submittable"
            from village_content_requests r
            left join villages v on v.id = r.village_id
            left join content_changes c on c.request_id = r.id and c.applied_at is not null
            where r.id in :ids and r.assigned_editor_id = :owner
              and r.status in ('DRAFT', 'REJECTED') and r.type = 'UPDATE_VILLAGE'
            """, nativeQuery = true)
    List<Availability> findAvailable(@Param("owner") UUID owner, @Param("ids") Collection<UUID> ids);
}
