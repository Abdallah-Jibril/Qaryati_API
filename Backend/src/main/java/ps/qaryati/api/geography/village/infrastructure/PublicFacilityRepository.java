package ps.qaryati.api.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.village.domain.PublicFacility;
import java.util.*;

public interface PublicFacilityRepository extends Repository<PublicFacility, UUID>
{
    Optional<PublicFacility> findByIdAndVillageId(UUID id, UUID villageId);
}
