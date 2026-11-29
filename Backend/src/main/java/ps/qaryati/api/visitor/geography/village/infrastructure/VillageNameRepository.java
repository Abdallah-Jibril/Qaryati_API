package ps.qaryati.api.visitor.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.visitor.geography.village.domain.VillageName;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence operations for village name records. */
public interface VillageNameRepository extends Repository<VillageName, UUID>
{
    /**
     * Finds a village name record that belongs to the specified village.
     *
     * @param id the identifier of the requested record
     * @param villageId the village ID
     * @return the matching village name if present
     */
    Optional<VillageName> findByIdAndVillageId(UUID id, UUID villageId);

    /**
     * Finds village name records matching village ID in.
     *
     * @param villageIds the village IDs included in this operation
     * @return the matching results in response order
     */
    List<SearchName> findSearchNamesByVillageIdIn(List<UUID> villageIds);

    /** Defines how the application handles search name. */
    interface SearchName
    {
        /**
         * Returns the village ID for the search name.
         *
         * @return the identifier of the selected or created record
         */
        UUID getVillageId();
        /**
         * Returns the name for the search name.
         *
         * @return the name value
         */
        String getName();
    }
}
