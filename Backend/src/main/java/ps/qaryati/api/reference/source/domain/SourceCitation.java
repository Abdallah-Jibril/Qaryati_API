package ps.qaryati.api.reference.source.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A source attached to a draft change with its locator and optional revisor decision. */
@Getter
@Entity
@Table(name = "source_citations")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SourceCitation extends BaseEntity
{
    @Column(name = "source_id", nullable = false)
    private UUID sourceId;
    @Column(name = "content_change_id", nullable = false)
    private UUID contentChangeId;
    @Column(name = "page_number", length = 50)
    private String pageNumber;
    @Column(name = "section_name", length = 200)
    private String sectionName;
    @Column(name = "reference_note", columnDefinition = "text")
    private String referenceNote;
    @Enumerated(EnumType.STRING)
    @Column(name = "evidence_status", nullable = false, length = 20)
    private EvidenceStatus evidenceStatus = EvidenceStatus.PENDING;
    @Column(name = "assessed_by")
    private UUID assessedBy;
    @Column(name = "assessment_note", columnDefinition = "text")
    private String assessmentNote;
    @Column(name = "assessed_at")
    private Instant assessedAt;

    /**
     * Creates a source citation with its required collaborators or values.
     *
     * @param changeId the proposed change ID
     * @param sourceId the catalog source ID
     * @param pageNumber the page number supplied to this operation
     * @param sectionName the section name supplied to this operation
     * @param referenceNote the reference note supplied to this operation
     */
    public SourceCitation(UUID changeId, UUID sourceId, String pageNumber, String sectionName, String referenceNote)
    {
        this.contentChangeId = changeId;
        this.sourceId = sourceId;
        this.pageNumber = pageNumber;
        this.sectionName = sectionName;
        this.referenceNote = referenceNote;
    }

    /**
     * Updates the normalized note that identifies support for the change.
     *
     * @param referenceNote the reference note supplied to this operation
     */
    public void reviseNote(String referenceNote)
    {
        if (!Objects.equals(this.referenceNote, referenceNote))
        {
            this.referenceNote = referenceNote;
            resetAssessment();
        }
    }

    /**
     * Stores the revisor decision, note, assessor, and assessment time.
     *
     * @param decision the decision supplied to this operation
     * @param revisorId the authenticated revisor ID
     * @param note the text recording the reason or source details
     * @param assessedAt the assessed at supplied to this operation
     */
    public void assess(EvidenceStatus decision, UUID revisorId, String note, Instant assessedAt)
    {
        if (evidenceStatus != EvidenceStatus.PENDING)
            throw new IllegalStateException("Citation evidence has already been assessed.");
        if (decision == null || decision == EvidenceStatus.PENDING)
            throw new IllegalArgumentException("Assessment must accept or reject the citation evidence.");
        if (revisorId == null || assessedAt == null)
            throw new IllegalArgumentException("Assessment metadata is required.");

        String normalizedNote = normalizeNote(note);
        if (decision == EvidenceStatus.REJECTED && normalizedNote == null)
            throw new IllegalArgumentException("A meaningful assessment note is required when evidence is rejected.");

        evidenceStatus = decision;
        assessedBy = revisorId;
        assessmentNote = normalizedNote;
        this.assessedAt = assessedAt;
    }

    /** Returns the reset assessment for this source citation. */
    private void resetAssessment()
    {
        evidenceStatus = EvidenceStatus.PENDING;
        assessedBy = null;
        assessmentNote = null;
        assessedAt = null;
    }

    /**
     * Normalizes note for the source citation operation.
     *
     * @param note the text recording the reason or source details
     * @return the normalize note value
     */
    private static String normalizeNote(String note)
    {
        if (note == null || note.isBlank()) return null;
        return note.trim();
    }
}
