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
@Table(name = "heritage_items")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HeritageItem extends BaseEntity
{
    @Column(name = "village_id", nullable = false)
    private UUID villageId;
    @Column(name = "arabic_name", length = 70)
    private String arabicName;
    @Column(name = "english_name", length = 70)
    private String englishName;
    @Column(name = "type", length = 50)
    private String type;
    @Column(name = "description", columnDefinition = "text")
    private String description;
    @Column(name = "historical_period", length = 150)
    private String historicalPeriod;
    @Column(name = "notes", columnDefinition = "text")
    private String notes;
}
