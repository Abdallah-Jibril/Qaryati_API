package ps.qaryati.api.editorial.contentrequest.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.util.UUID;

/** A numbered review of one submitted content request. */
@Entity
@Table(name = "review_cycles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewCycle extends BaseEntity
{
    @Column(name = "reviewer_id", nullable = false)
    private UUID reviewerId;

    @Column(nullable = false, length = 20)
    private String status;
}
