package ps.qaryati.api.editorial.contentrequest.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.editorial.contentrequest.domain.ContentChange;
import java.util.*;

public interface ContentChangeRepository extends Repository<ContentChange, UUID>
{
    List<ContentChange> findAllByRequestIdOrderByCreatedAtAscIdAsc(UUID requestId);
    ContentChange save(ContentChange change);
    void delete(ContentChange change);
    void flush();
}
