package ps.qaryati.api.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.village.domain.EconomicActivity;
import java.util.*;

public interface EconomicActivityRepository extends Repository<EconomicActivity, UUID>
{
    Optional<EconomicActivity> findByIdAndVillageId(UUID id, UUID villageId);
}
