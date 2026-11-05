package ps.qaryati.api.reference.source.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.reference.source.domain.Source;
import ps.qaryati.api.reference.source.domain.SourceType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SourceRepository extends Repository<Source, UUID>
{
    Source save(Source source);

    Source saveAndFlush(Source source);

    Optional<Source> findById(UUID id);

    List<Source> findAllById(Iterable<UUID> ids);

    List<Source> findAllByType(SourceType type);

    List<Source> findAllByTypeAndIdNot(SourceType type, UUID id);

    List<Source> findAllByOrderByTitleAsc();
}
