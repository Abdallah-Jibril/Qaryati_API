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
@Table(name = "village_names")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VillageName extends BaseEntity
{
    @Column(name = "village_id", nullable = false)
    private UUID villageId;
    @Column(name = "name", length = 50)
    private String name;
    @Column(name = "language", length = 5)
    private String language;
    @Column(name = "type", length = 30)
    private String type;
    @Column(name = "from_year")
    private Integer fromYear;
    @Column(name = "to_year")
    private Integer toYear;
    @Column(name = "note", columnDefinition = "text")
    private String note;
}
