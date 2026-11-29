package ps.qaryati.api.visitor.geography.village.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.math.BigDecimal;
import java.util.UUID;

/** Published or unpublished village data and its administrative status. */
@Getter
@Entity
@Table(name = "villages")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Village extends BaseEntity
{
    public static final int NAME_MAX_LENGTH = 50;

    @Column(name = "governorate_id", nullable = false)
    private UUID governorateId;

    @Column(name = "arabic_name", nullable = false, length = NAME_MAX_LENGTH)
    private String arabicName;

    @Column(name = "english_name", nullable = false, length = NAME_MAX_LENGTH)
    private String englishName;

    @Column(name = "latitude", precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    /** Allowed administrative status values for village. */
    public enum AdministrativeStatus { DRAFT, PUBLISHED, ARCHIVED }

    /**
     * Updates the administrative status with the supplied values.
     *
     * @param administrativeStatus the administrative status supplied to this operation
     */
    public void updateAdministrativeStatus(AdministrativeStatus administrativeStatus)
    {
        status = administrativeStatus.name();
    }

    @Column(name = "name_origin", columnDefinition = "TEXT")
    private String nameOrigin;

    @Column(name = "location_description", columnDefinition = "TEXT")
    private String locationDescription;

    @Column(name = "elevation_meters", precision = 8, scale = 2)
    private BigDecimal elevationMeters;

    @Column(name = "land_area_dunams", precision = 14, scale = 2)
    private BigDecimal landAreaDunams;

    @Column(name = "historical_overview", columnDefinition = "TEXT")
    private String historicalOverview;

    @Column(name = "local_authority_name", length = 50)
    private String localAuthorityName;

    @Column(name = "local_authority_type", length = 30)
    private String localAuthorityType;

    /**
     * Creates an unpublished village record for an editor’s assigned work.
     *
     * @param governorateId the governorate ID used to scope the operation
     * @param arabicName the arabic name supplied to this operation
     * @param englishName the english name supplied to this operation
     * @param latitude the latitude in decimal degrees
     * @param longitude the longitude in decimal degrees
     * @param locationDescription the location description supplied to this operation
     * @return the resulting village
     */
    public static Village draft(UUID governorateId, String arabicName, String englishName,
                                BigDecimal latitude, BigDecimal longitude, String locationDescription)
    {
        Village village = new Village();
        village.governorateId = governorateId;
        village.arabicName = arabicName;
        village.englishName = englishName;
        village.latitude = latitude;
        village.longitude = longitude;
        village.locationDescription = locationDescription;
        village.status = "DRAFT";
        return village;
    }
}
