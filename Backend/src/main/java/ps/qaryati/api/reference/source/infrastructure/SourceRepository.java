package ps.qaryati.api.reference.source.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.reference.source.domain.Source;
import ps.qaryati.api.reference.source.domain.SourceType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence operations for source records. */
public interface SourceRepository extends Repository<Source, UUID>
{
    /**
     * Saves the source record.
     *
     * @param source the source supplied to this operation
     * @return the resulting source
     */
    Source save(Source source);

    /**
     * Saves the source record and flushes pending changes.
     *
     * @param source the source supplied to this operation
     * @return the resulting source
     */
    Source saveAndFlush(Source source);

    /**
     * Finds the source by its unique ID.
     *
     * @param id the identifier of the requested record
     * @return the matching source if present
     */
    Optional<Source> findById(UUID id);

    /**
     * Finds source records matching ID.
     *
     * @param ids the IDs supplied to this operation
     * @return the matching results in response order
     */
    List<Source> findAllById(Iterable<UUID> ids);

    /**
     * Finds source records matching type.
     *
     * @param type the type supplied to this operation
     * @return the matching results in response order
     */
    List<Source> findAllByType(SourceType type);

    /**
     * Finds source records matching type and ID not.
     *
     * @param type the type supplied to this operation
     * @param id the identifier of the requested record
     * @return the matching results in response order
     */
    List<Source> findAllByTypeAndIdNot(SourceType type, UUID id);

    /**
     * Lists source records ordered by title ascending.
     *
     * @return the matching results in response order
     */
    List<Source> findAllByOrderByTitleAsc();
}
