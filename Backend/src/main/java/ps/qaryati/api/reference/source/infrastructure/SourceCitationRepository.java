package ps.qaryati.api.reference.source.infrastructure;

import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import java.util.*;

public interface SourceCitationRepository extends Repository<SourceCitation, UUID>
{
    List<SourceCitation> findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(Collection<UUID> changeIds);
    SourceCitation save(SourceCitation citation);
    SourceCitation saveAndFlush(SourceCitation citation);
    Optional<SourceCitation> findById(UUID id);
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select citation from SourceCitation citation where citation.id = :id")
    Optional<SourceCitation> findByIdForUpdate(@Param("id") UUID id);
    void deleteAll(Iterable<? extends SourceCitation> citations);
    void flush();
}
