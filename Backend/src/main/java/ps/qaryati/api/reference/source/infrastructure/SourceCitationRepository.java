package ps.qaryati.api.reference.source.infrastructure;

import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import java.util.*;

/** Persistence operations for source citation records. */
public interface SourceCitationRepository extends Repository<SourceCitation, UUID>
{
    /**
     * Finds source citation records matching content change ID in.
     *
     * @param changeIds the change IDs included in this operation
     * @return the matching results in response order
     */
    List<SourceCitation> findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(Collection<UUID> changeIds);
    /**
     * Saves the source citation record.
     *
     * @param citation the citation supplied to this operation
     * @return the resulting source citation
     */
    SourceCitation save(SourceCitation citation);
    /**
     * Saves the source citation record and flushes pending changes.
     *
     * @param citation the citation supplied to this operation
     * @return the resulting source citation
     */
    SourceCitation saveAndFlush(SourceCitation citation);
    /**
     * Finds the source citation by its unique ID.
     *
     * @param id the identifier of the requested record
     * @return the matching source citation if present
     */
    Optional<SourceCitation> findById(UUID id);
    /**
     * Finds the source citation by ID and locks the row for a write.
     *
     * @param id the identifier of the requested record
     * @return the matching source citation if present
     */
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select citation from SourceCitation citation where citation.id = :id")
    Optional<SourceCitation> findByIdForUpdate(@Param("id") UUID id);
    /**
     * Deletes the supplied source citation records.
     *
     * @param citations the citations supplied to this operation
     */
    void deleteAll(Iterable<? extends SourceCitation> citations);
    /** Flushes pending persistence changes to the database. */
    void flush();
}
