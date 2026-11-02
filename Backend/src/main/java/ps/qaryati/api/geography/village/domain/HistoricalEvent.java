package ps.qaryati.api.geography.village.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import ps.qaryati.api.shared.domain.BaseEntity;
import java.math.BigDecimal;
import java.util.UUID;

/** Published data is read-only in the editorial draft workflow. */
@Getter
@Entity
@Immutable
@Table(name = "historical_events")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HistoricalEvent extends BaseEntity
{
    @Column(name = "village_id", nullable = false)
    private UUID villageId;
    @Column(name = "title", length = 100)
    private String title;
    @Column(name = "description", columnDefinition = "text")
    private String description;
    @Column(name = "start_year")
    private Integer startYear;
    @Column(name = "end_year")
    private Integer endYear;
    @Column(name = "date_precision", length = 30)
    private String datePrecision;
    @Column(name = "notes", columnDefinition = "text")
    private String notes;
}
