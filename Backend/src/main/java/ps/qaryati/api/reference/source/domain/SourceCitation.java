package ps.qaryati.api.reference.source.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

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

    public SourceCitation(UUID changeId, UUID sourceId, String pageNumber, String sectionName, String referenceNote)
    {
        this.contentChangeId = changeId;
        this.sourceId = sourceId;
        this.pageNumber = pageNumber;
        this.sectionName = sectionName;
        this.referenceNote = referenceNote;
    }

    public void reviseNote(String referenceNote)
    {
        if (!Objects.equals(this.referenceNote, referenceNote))
        {
            this.referenceNote = referenceNote;
            resetAssessment();
        }
    }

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

    private void resetAssessment()
    {
        evidenceStatus = EvidenceStatus.PENDING;
        assessedBy = null;
        assessmentNote = null;
        assessedAt = null;
    }

    private static String normalizeNote(String note)
    {
        if (note == null || note.isBlank()) return null;
        return note.trim();
    }
}
