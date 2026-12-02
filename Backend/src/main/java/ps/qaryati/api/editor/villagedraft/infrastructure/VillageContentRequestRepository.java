package ps.qaryati.api.editor.villagedraft.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import ps.qaryati.api.editor.villagedraft.domain.VillageContentRequest;
import java.util.*;
import java.time.Instant;

/** Persistence operations for village content request records. */
public interface VillageContentRequestRepository extends Repository<VillageContentRequest, UUID>
{
    /**
     * Saves the village content request record and flushes pending changes.
     *
     * @param request the request values validated before applying the operation
     * @return the resulting village content request
     */
    VillageContentRequest saveAndFlush(VillageContentRequest request);
    /**
     * Finds village content request records matching ID and assigned editor ID.
     *
     * @param id the identifier of the requested record
     * @param editorId the editor account ID
     * @return the matching village content request if present
     */
    Optional<VillageContentRequest> findByIdAndAssignedEditorId(UUID id, UUID editorId);

    /** Lists owned requests that have already entered a review cycle. */
    Page<VillageContentRequest> findByAssignedEditorIdAndCurrentReviewCycleGreaterThan(
            UUID editorId, int cycle, Pageable pageable);
    /**
     * Finds the village content request by its unique ID.
     *
     * @param id the identifier of the requested record
     * @return the matching village content request if present
     */
    Optional<VillageContentRequest> findById(UUID id);

    /**
     * Finds the most recent content request of the given type for a village.
     *
     * @param villageId the village associated with the request
     * @param type the content request type
     * @return the matching request, if present
     */
    Optional<VillageContentRequest> findFirstByVillageIdAndTypeOrderByCreatedAtDescIdDesc(UUID villageId, String type);

    /**
     * Locks the request before a review decision or application of its changes.
     *
     * @param id the content request ID
     * @return the locked request, if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<VillageContentRequest> findLockedById(UUID id);
    /**
     * Checks whether the village content request has review history.
     *
     * @param id the identifier of the requested record
     * @return whether the stated condition holds
     */
    @Query(value = "select exists(select 1 from review_cycles where request_id = :id)", nativeQuery = true)
    boolean hasReviewHistory(@Param("id") UUID id);
    /**
     * Deletes the draft only if it still satisfies the claimed version and deletion conditions.
     *
     * @param id the identifier of the requested record
     * @param owner the editor who owns the request
     * @param version the record version used for optimistic concurrency
     * @return the computed numeric value
     */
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
    /**
     * Checks whether a village content request record matches the given assigned editor ID and village ID and status.
     *
     * @param editorId the editor account ID
     * @param villageId the village ID
     * @param status the status used for validation or filtering
     * @return whether the stated condition holds
     */
    boolean existsByAssignedEditorIdAndVillageIdAndStatus(UUID editorId, UUID villageId, String status);
    /**
     * Checks whether a village content request record matches the given assigned editor ID and status in.
     *
     * @param editorId the editor account ID
     * @param statuses the statuses included in this operation
     * @return whether the stated condition holds
     */
    boolean existsByAssignedEditorIdAndStatusIn(UUID editorId, Collection<String> statuses);

    /**
     * Finds drafts for the village content request operation.
     *
     * @param owner the editor who owns the request
     * @param villageId the village ID
     * @param pageable the page bounds and ordering
     * @return the requested page and its pagination totals
     */
    @Query("""
            select r from VillageContentRequest r
            where r.assignedEditorId = :owner and r.status = 'DRAFT' and r.type = 'UPDATE_VILLAGE'
              and (:villageId is null or r.villageId = :villageId)
            """)
    Page<VillageContentRequest> findDrafts(@Param("owner") UUID owner, @Param("villageId") UUID villageId, Pageable pageable);

    // Every child mutation must pass through this root version gateway first.
    // Clear the persistence context so no stale managed root can overwrite the CAS.
    /**
     * Atomically claims the expected draft version before a dependent write.
     *
     * @param id the identifier of the requested record
     * @param owner the editor who owns the request
     * @param version the record version used for optimistic concurrency
     * @return the computed numeric value
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update VillageContentRequest r
            set r.version = r.version + 1, r.updatedAt = CURRENT_TIMESTAMP
            where r.id = :id and r.assignedEditorId = :owner
              and r.status = 'DRAFT' and r.type = 'UPDATE_VILLAGE' and r.version = :version
            """)
    int claimVersion(@Param("id") UUID id, @Param("owner") UUID owner, @Param("version") long version);

    /** Advances an owned draft at the expected version to pending review and increments its cycle number. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update VillageContentRequest r
            set r.version = r.version + 1, r.updatedAt = CURRENT_TIMESTAMP
            where r.id = :id and r.assignedEditorId = :owner
              and r.status = 'REJECTED' and r.type = 'UPDATE_VILLAGE' and r.version = :version
            """)
    int claimRejectedVersion(@Param("id") UUID id, @Param("owner") UUID owner, @Param("version") long version);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update VillageContentRequest r
            set r.status = 'PENDING_REVIEW', r.submittedAt = :submittedAt,
                r.currentReviewCycle = r.currentReviewCycle + 1,
                r.version = r.version + 1, r.updatedAt = CURRENT_TIMESTAMP
            where r.id = :id and r.assignedEditorId = :owner
              and r.status = 'DRAFT' and r.type = :type and r.version = :version
              and (r.currentReviewCycle = 0 or exists (
                  select 1 from ReviewCycle c where c.requestId = r.id
                    and c.cycleNumber = r.currentReviewCycle and c.status = 'WITHDRAWN'))
            """)
    int submit(@Param("id") UUID id, @Param("owner") UUID owner,
               @Param("version") long version, @Param("submittedAt") Instant submittedAt,
               @Param("type") String type);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update VillageContentRequest r
            set r.status = 'PENDING_REVIEW', r.submittedAt = :submittedAt,
                r.currentReviewCycle = r.currentReviewCycle + 1,
                r.version = r.version + 1, r.updatedAt = CURRENT_TIMESTAMP
            where r.id = :id and r.assignedEditorId = :owner
              and r.status = 'REJECTED' and r.version = :version
              and exists (select 1 from ReviewCycle c where c.requestId = r.id
                  and c.cycleNumber = r.currentReviewCycle and c.status = 'REJECTED')
            """)
    int resubmit(@Param("id") UUID id, @Param("owner") UUID owner,
                 @Param("version") long version, @Param("submittedAt") Instant submittedAt);
}
