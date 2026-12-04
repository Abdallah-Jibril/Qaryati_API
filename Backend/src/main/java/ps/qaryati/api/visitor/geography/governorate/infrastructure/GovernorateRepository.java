package ps.qaryati.api.visitor.geography.governorate.infrastructure;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import ps.qaryati.api.visitor.geography.governorate.domain.Governorate;

import java.util.List;
import java.util.UUID;

/** Persistence operations for governorate records. */
public interface GovernorateRepository extends Repository<Governorate, UUID>
{
    /**
     * Lists governorate records ordered by english name ascending.
     *
     * @return the matching results in response order
     */
    List<Governorate> findAllByOrderByEnglishNameAsc();

    /**
     * Checks whether a governorate record matches the given ID.
     *
     * @param id the identifier of the requested record
     * @return whether the stated condition holds
     */
    boolean existsById(UUID id);

    /**
     * Serializes draft village creation in a governorate until the current transaction ends.
     * The application role can read governorates but does not update their rows.
     *
     * @param id the identifier of the requested record
     */
    @Query(value = """
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('qaryati:new-village:' || CAST(:id AS text), 0))
            """, nativeQuery = true)
    void lockVillageCreation(@Param("id") UUID id);
}
