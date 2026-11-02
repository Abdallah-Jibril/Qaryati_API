package ps.qaryati.api.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.village.domain.VillageName;
import java.util.*;

public interface VillageNameRepository extends Repository<VillageName, UUID>
{
    Optional<VillageName> findByIdAndVillageId(UUID id, UUID villageId);
}
