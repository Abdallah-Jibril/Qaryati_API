package ps.qaryati.api.revisor.reviewrequest.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.util.Set;
import java.util.UUID;

/** Read model for content changes that are part of a recorded review conflict. */
@Entity
@Immutable
@Table(name = "conflict_cases")
public class ReviewConflict extends BaseEntity
{
    @Column(nullable = false, length = 30)
    private String status;

    @ElementCollection
    @CollectionTable(name = "conflict_case_changes", joinColumns = @JoinColumn(name = "conflict_case_id"))
    @Column(name = "content_change_id")
    private Set<UUID> changeIds;
}
