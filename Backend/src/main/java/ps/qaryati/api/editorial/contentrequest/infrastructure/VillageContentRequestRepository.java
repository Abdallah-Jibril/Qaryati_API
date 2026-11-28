package ps.qaryati.api.editorial.contentrequest.infrastructure;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import ps.qaryati.api.editorial.contentrequest.domain.VillageContentRequest;
import java.util.*;

public interface VillageContentRequestRepository extends Repository<VillageContentRequest, UUID>
{
    VillageContentRequest saveAndFlush(VillageContentRequest request);
    Optional<VillageContentRequest> findByIdAndAssignedEditorId(UUID id, UUID editorId);
    Optional<VillageContentRequest> findById(UUID id);
    @Query(value = "select exists(select 1 from review_cycles where request_id = :id)", nativeQuery = true)
    boolean hasReviewHistory(@Param("id") UUID id);
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            delete from village_content_requests r
            where r.id = :id and r.assigned_editor_id = :owner and r.created_by_staff_id = :owner
              and r.status = 'DRAFT' and r.type = 'UPDATE_VILLAGE' and r.version = :version
              and r.current_review_cycle = 0
              and not exists (select 1 from review_cycles rc where rc.request_id = r.id)
              and not exists (select 1 from content_changes cc where cc.request_id = r.id and cc.applied_at is not null)
            """, nativeQuery = true)
    int deleteClaimed(@Param("id") UUID id, @Param("owner") UUID owner, @Param("version") long version);
    boolean existsByAssignedEditorIdAndVillageIdAndStatus(UUID editorId, UUID villageId, String status);
    boolean existsByAssignedEditorIdAndStatusIn(UUID editorId, Collection<String> statuses);

    @Query("""
            select r from VillageContentRequest r
            where r.assignedEditorId = :owner and r.status = 'DRAFT' and r.type = 'UPDATE_VILLAGE'
              and (:villageId is null or r.villageId = :villageId)
            """)
    Page<VillageContentRequest> findDrafts(@Param("owner") UUID owner, @Param("villageId") UUID villageId, Pageable pageable);

    // Every child mutation must pass through this root version gateway first.
    // Clear the persistence context so no stale managed root can overwrite the CAS.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update VillageContentRequest r
            set r.version = r.version + 1, r.updatedAt = CURRENT_TIMESTAMP
            where r.id = :id and r.assignedEditorId = :owner
              and r.status = 'DRAFT' and r.type = 'UPDATE_VILLAGE' and r.version = :version
            """)
    int claimVersion(@Param("id") UUID id, @Param("owner") UUID owner, @Param("version") long version);
}
