package ps.qaryati.api.editor.villagedraft.infrastructure;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import ps.qaryati.api.editor.villagedraft.domain.VillageContentRequest;

import java.util.UUID;

/** Editor-owned Admin assignments; separate from UPDATE_VILLAGE draft queries. */
public interface AssignedNewVillageRepository extends Repository<VillageContentRequest, UUID>
{
    /** Pages an editor's open new-village assignments, optionally restricted to one village. */
    @Query("select r from VillageContentRequest r where r.assignedEditorId = :owner "
            + "and r.type = 'NEW_VILLAGE' and r.status in ('DRAFT', 'REJECTED') "
            + "and exists (select v.id from Village v where v.id = r.villageId and v.status = 'DRAFT') "
            + "and (:villageId is null or r.villageId = :villageId)")
    Page<VillageContentRequest> findOpen(@Param("owner") UUID owner,
                                         @Param("villageId") UUID villageId, Pageable pageable);

    /** Advances the matching draft version so a stale edit cannot claim the same revision. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update VillageContentRequest r set r.version = r.version + 1, "
            + "r.updatedAt = CURRENT_TIMESTAMP where r.id = :id and r.assignedEditorId = :owner "
            + "and r.type = 'NEW_VILLAGE' and r.status = 'DRAFT' and r.version = :version")
    int claimVersion(@Param("id") UUID id, @Param("owner") UUID owner, @Param("version") long version);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update VillageContentRequest r set r.version = r.version + 1, "
            + "r.updatedAt = CURRENT_TIMESTAMP where r.id = :id and r.assignedEditorId = :owner "
            + "and r.type = 'NEW_VILLAGE' and r.status = 'REJECTED' and r.version = :version")
    int claimRejectedVersion(@Param("id") UUID id, @Param("owner") UUID owner, @Param("version") long version);
}
