package ps.qaryati.api.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.village.domain.HeritageItem;
import java.util.*;

public interface HeritageItemRepository extends Repository<HeritageItem, UUID>
{
    Optional<HeritageItem> findByIdAndVillageId(UUID id, UUID villageId);
}
