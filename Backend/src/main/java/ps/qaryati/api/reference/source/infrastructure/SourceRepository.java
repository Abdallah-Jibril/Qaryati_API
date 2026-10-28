package ps.qaryati.api.reference.source.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.reference.source.domain.Source;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SourceRepository extends Repository<Source, UUID>
{
    Source save(Source source);

    Optional<Source> findById(UUID id);

    List<Source> findAllByOrderByTitleAsc();
}