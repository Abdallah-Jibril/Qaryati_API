package ps.qaryati.api.geography.village.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import ps.qaryati.api.geography.village.domain.Village;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VillageRepository extends Repository<Village, UUID> {

    Optional<Village> findById(UUID id);

    Village save(Village village);

    boolean existsByGovernorateIdAndArabicNameIgnoreCase(UUID governorateId, String arabicName);

    boolean existsByGovernorateIdAndEnglishNameIgnoreCase(UUID governorateId, String englishName);

    // =========================================================
    // 1. List All Published Villages
    // =========================================================

    List<Village> findAllByStatusOrderByEnglishNameAsc(String status);

    List<Village> findAllByStatusAndLatitudeBetween(String status, BigDecimal south, BigDecimal north);

    // =========================================================
    // 2. Get Published Village Details by ID — PR #10
    // =========================================================

    Optional<Village> findByIdAndStatus(UUID id, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Village> findLockedById(UUID id);

    // =========================================================
    // 3. Search, Filter and Paginate Villages — PR #8
    // =========================================================

    @Query("""
            SELECT v
            FROM Village v
            WHERE v.status = :status
              AND (:governorateId IS NULL
                   OR v.governorateId = :governorateId)
              AND (
                   :name IS NULL
                   OR LOWER(v.arabicName) LIKE LOWER(CONCAT('%', :name, '%'))
                   OR LOWER(v.englishName) LIKE LOWER(CONCAT('%', :name, '%'))
              )
            """)
    Page<Village> searchPublishedVillages(
            @Param("status") String status,
            @Param("governorateId") UUID governorateId,
            @Param("name") String name,
            Pageable pageable
    );
}
