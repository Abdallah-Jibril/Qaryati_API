package ps.qaryati.api.reference.source.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import java.util.*;

public interface SourceCitationRepository extends Repository<SourceCitation, UUID>
{
    List<SourceCitation> findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(Collection<UUID> changeIds);
    SourceCitation save(SourceCitation citation);
    void deleteAll(Iterable<? extends SourceCitation> citations);
    void flush();
}
