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
@Table(name = "population_records")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PopulationRecord extends BaseEntity
{
    @Column(name = "village_id", nullable = false)
    private UUID villageId;
    @Column(name = "population_value")
    private Long populationValue;
    @Column(name = "reference_year")
    private Integer referenceYear;
    @Column(name = "record_type", length = 30)
    private String recordType;
    @Column(name = "notes", columnDefinition = "text")
    private String notes;
}
