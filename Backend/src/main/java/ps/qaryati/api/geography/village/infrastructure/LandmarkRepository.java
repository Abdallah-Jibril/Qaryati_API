package ps.qaryati.api.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.village.domain.Landmark;
import java.util.*;

public interface LandmarkRepository extends Repository<Landmark, UUID>
{
    Optional<Landmark> findByIdAndVillageId(UUID id, UUID villageId);
}
