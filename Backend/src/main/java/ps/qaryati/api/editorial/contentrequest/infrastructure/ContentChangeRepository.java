package ps.qaryati.api.editorial.contentrequest.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.editorial.contentrequest.domain.ContentChange;
import java.util.*;

/** Persistence operations for content change records. */
public interface ContentChangeRepository extends Repository<ContentChange, UUID>
{
    /**
     * Finds content change records matching request ID.
     *
     * @param requestId the content request ID
     * @return the matching results in response order
     */
    List<ContentChange> findAllByRequestIdOrderByCreatedAtAscIdAsc(UUID requestId);
    /**
     * Saves the content change record.
     *
     * @param change the change supplied to this operation
     * @return the resulting content change
     */
    ContentChange save(ContentChange change);
    /**
     * Deletes the supplied content change record.
     *
     * @param change the change supplied to this operation
     */
    void delete(ContentChange change);
    /** Flushes pending persistence changes to the database. */
    void flush();
}
