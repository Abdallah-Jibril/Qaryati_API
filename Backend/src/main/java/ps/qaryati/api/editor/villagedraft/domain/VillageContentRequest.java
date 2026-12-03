package ps.qaryati.api.editor.villagedraft.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;
import java.time.Instant;
import java.util.UUID;

/** Editor proposal and its owner, request type, lifecycle, and optimistic version. */
@Getter
@Entity
@Table(name = "village_content_requests")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VillageContentRequest extends BaseEntity
{
    @Column(name = "village_id", nullable = false)
    private UUID villageId;
    @Column(name = "origin_suggestion_id")
    private UUID originSuggestionId;
    @Column(name = "assigned_editor_id")
    private UUID assignedEditorId;
    @Column(name = "created_by_staff_id")
    private UUID createdByStaffId;
    @Column(nullable = false, length = 30)
    private String type;
    @Column(nullable = false, length = 30)
    private String status;
    @Column(nullable = false, length = 100)
    private String title;
    @Column(name = "current_review_cycle", nullable = false)
    private int currentReviewCycle;
    @Column(name = "submitted_at")
    private Instant submittedAt;
    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "approved_at")
    private Instant approvedAt;

    /**
     * Marks the request as approved after its changes have been applied.
     *
     * @param when the time the current review was approved
     */
    public void recordApproval(Instant when)
    {
        status = "APPROVED";
        approvedAt = when;
    }

    /** Marks the original request as rejected and retains its current cycle for history. */
    public void recordRejection()
    {
        status = "REJECTED";
    }

    /**
     * Creates a village content request from the supplied values.
     *
     * @param villageId the village ID
     * @param editorId the editor account ID
     */
    public VillageContentRequest(UUID villageId, UUID editorId)
    {
        this.villageId = villageId;
        this.assignedEditorId = editorId;
        this.createdByStaffId = editorId;
        this.type = "UPDATE_VILLAGE";
        this.status = "DRAFT";
        this.title = "Village information draft";
    }

    /**
     * Creates a private new-village request assigned to the designated editor.
     *
     * @param villageId the village ID
     * @param suggestionId the visitor suggestion ID
     * @param adminId the administrator who initiated the operation
     * @param editorId the editor account ID
     * @param title the title supplied to this operation
     * @return the resulting village content request
     */
    public static VillageContentRequest assignedNewVillage(UUID villageId, UUID suggestionId, UUID adminId,
                                                           UUID editorId, String title)
    {
        VillageContentRequest request = new VillageContentRequest();
        request.villageId = villageId;
        request.originSuggestionId = suggestionId;
        request.createdByStaffId = adminId;
        request.assignedEditorId = editorId;
        request.type = "NEW_VILLAGE";
        request.status = "DRAFT";
        request.title = title;
        return request;
    }
}
