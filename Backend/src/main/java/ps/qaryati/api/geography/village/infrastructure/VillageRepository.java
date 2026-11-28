package ps.qaryati.api.geography.village.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;

import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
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

    boolean existsByIdAndStatus(UUID id, String status);

    long countByStatus(String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Village> findLockedById(UUID id);

    Page<Village> findAllByStatus(String status, Pageable pageable);

    Page<Village> findAllByStatusAndGovernorateId(String status, UUID governorateId, Pageable pageable);

    List<VillageSummaryResponse> findSummariesByStatus(String status);

    List<VillageSummaryResponse> findSummariesByStatusAndGovernorateId(String status, UUID governorateId);
}
