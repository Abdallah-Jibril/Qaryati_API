package ps.qaryati.api.reference.source.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;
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
    @Column(name = "evidence_status", nullable = false, length = 20)
    private String evidenceStatus = "PENDING";

    public SourceCitation(UUID changeId, UUID sourceId, String pageNumber, String sectionName, String referenceNote)
    {
        this.contentChangeId = changeId;
        this.sourceId = sourceId;
        this.pageNumber = pageNumber;
        this.sectionName = sectionName;
        this.referenceNote = referenceNote;
    }

    public void reviseNote(String referenceNote) { this.referenceNote = referenceNote; }
}
