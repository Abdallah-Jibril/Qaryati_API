package ps.qaryati.api.visitor.geography.village.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;

import ps.qaryati.api.visitor.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.visitor.geography.village.domain.Village;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence operations for village records. */
public interface VillageRepository extends Repository<Village, UUID> {

    /**
     * Finds the village by its unique ID.
     *
     * @param id the identifier of the requested record
     * @return the matching village if present
     */
    Optional<Village> findById(UUID id);

    /**
     * Loads the villages referenced by a page of suggestions in one query.
     *
     * @param ids the village IDs on the page
     * @return the matching village records
     */
    List<Village> findAllByIdIn(Collection<UUID> ids);

    /**
     * Saves the village record.
     *
     * @param village the village supplied to this operation
     * @return the resulting village
     */
    Village save(Village village);

    /**
     * Checks whether a village record matches the given governorate ID and arabic name ignore case.
     *
     * @param governorateId the governorate ID used to scope the operation
     * @param arabicName the arabic name supplied to this operation
     * @return whether the stated condition holds
     */
    boolean existsByGovernorateIdAndArabicNameIgnoreCase(UUID governorateId, String arabicName);

    /**
     * Checks whether a village record matches the given governorate ID and english name ignore case.
     *
     * @param governorateId the governorate ID used to scope the operation
     * @param englishName the english name supplied to this operation
     * @return whether the stated condition holds
     */
    boolean existsByGovernorateIdAndEnglishNameIgnoreCase(UUID governorateId, String englishName);

    // =========================================================
    // 1. List All Published Villages
    // =========================================================

    /**
     * Finds village records matching status.
     *
     * @param status the status used for validation or filtering
     * @return the matching results in response order
     */
    List<Village> findAllByStatusOrderByEnglishNameAsc(String status);

    /**
     * Finds village records matching status and latitude between.
     *
     * @param status the status used for validation or filtering
     * @param south the south supplied to this operation
     * @param north the north supplied to this operation
     * @return the matching results in response order
     */
    List<Village> findAllByStatusAndLatitudeBetween(String status, BigDecimal south, BigDecimal north);

    // =========================================================
    // 2. Get Published Village Details by ID — PR #10
    // =========================================================

    /**
     * Finds village records matching ID and status.
     *
     * @param id the identifier of the requested record
     * @param status the status used for validation or filtering
     * @return the matching village if present
     */
    Optional<Village> findByIdAndStatus(UUID id, String status);

    /**
     * Checks whether a village record matches the given ID and status.
     *
     * @param id the identifier of the requested record
     * @param status the status used for validation or filtering
     * @return whether the stated condition holds
     */
    boolean existsByIdAndStatus(UUID id, String status);

    /**
     * Counts village records with the given status.
     *
     * @param status the status used for validation or filtering
     * @return the computed numeric value
     */
    long countByStatus(String status);

    /**
     * Finds the village by ID and locks the row for a write.
     *
     * @param id the identifier of the requested record
     * @return the matching village if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Village> findLockedById(UUID id);

    /**
     * Finds village records matching status.
     *
     * @param status the status used for validation or filtering
     * @param pageable the page bounds and ordering
     * @return the requested page and its pagination totals
     */
    Page<Village> findAllByStatus(String status, Pageable pageable);

    /**
     * Finds village records matching status and governorate ID.
     *
     * @param status the status used for validation or filtering
     * @param governorateId the governorate ID used to scope the operation
     * @param pageable the page bounds and ordering
     * @return the requested page and its pagination totals
     */
    Page<Village> findAllByStatusAndGovernorateId(String status, UUID governorateId, Pageable pageable);

    /**
     * Finds village records matching status.
     *
     * @param status the status used for validation or filtering
     * @return the matching results in response order
     */
    List<VillageSummaryResponse> findSummariesByStatus(String status);

    /**
     * Finds village records matching status and governorate ID.
     *
     * @param status the status used for validation or filtering
     * @param governorateId the governorate ID used to scope the operation
     * @return the matching results in response order
     */
    List<VillageSummaryResponse> findSummariesByStatusAndGovernorateId(String status, UUID governorateId);
}
