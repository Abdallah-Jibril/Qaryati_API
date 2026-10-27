package ps.qaryati.api.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.village.domain.Village;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VillageRepository extends Repository<Village, UUID> {

    List<Village> findAllByStatusOrderByEnglishNameAsc(String status);

    Optional<Village> findByIdAndStatus(UUID id, String status);
}