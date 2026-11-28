package ps.qaryati.api.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.village.domain.VillageName;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VillageNameRepository extends Repository<VillageName, UUID>
{
    Optional<VillageName> findByIdAndVillageId(UUID id, UUID villageId);

    List<SearchName> findSearchNamesByVillageIdIn(List<UUID> villageIds);

    interface SearchName
    {
        UUID getVillageId();
        String getName();
    }
}
