package ps.qaryati.api.visitor.geography.village.application;

import org.springframework.stereotype.Component;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageHighlights;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageHighlights.Item;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageHighlights.PopulationFigure;
import ps.qaryati.api.visitor.geography.village.infrastructure.EconomicActivityRepository;
import ps.qaryati.api.visitor.geography.village.infrastructure.HeritageItemRepository;
import ps.qaryati.api.visitor.geography.village.infrastructure.LandmarkRepository;
import ps.qaryati.api.visitor.geography.village.infrastructure.PopulationRecordRepository;
import ps.qaryati.api.visitor.geography.village.infrastructure.PublicFacilityRepository;

import java.util.UUID;

/** Reads visitor-facing sections within the transaction that loads a published village. */
@Component
class VillageHighlightsReader
{
    private final LandmarkRepository landmarks;
    private final HeritageItemRepository heritage;
    private final EconomicActivityRepository activities;
    private final PublicFacilityRepository facilities;
    private final PopulationRecordRepository population;

    /**
     * Connects the public record categories to the village profile.
     *
     * @param landmarks the landmark repository
     * @param heritage the heritage repository
     * @param activities the economic activity repository
     * @param facilities the public facility repository
     * @param population the published population record repository
     */
    VillageHighlightsReader(LandmarkRepository landmarks, HeritageItemRepository heritage,
                            EconomicActivityRepository activities, PublicFacilityRepository facilities,
                            PopulationRecordRepository population)
    {
        this.landmarks = landmarks;
        this.heritage = heritage;
        this.activities = activities;
        this.facilities = facilities;
        this.population = population;
    }

    /**
     * Reads public profile entries and population figures.
     *
     * @param villageId the identifier of the published village
     * @return the visitor-facing sections
     */
    VillageHighlights read(UUID villageId)
    {
        return new VillageHighlights(
                landmarks.findAllByVillageIdOrderByArabicNameAscIdAsc(villageId).stream()
                        .map(row -> new Item(row.getArabicName(), row.getEnglishName(), row.getType(), row.getDescription()))
                        .toList(),
                heritage.findAllByVillageIdOrderByArabicNameAscIdAsc(villageId).stream()
                        .map(row -> new Item(row.getArabicName(), row.getEnglishName(), row.getType(), row.getDescription()))
                        .toList(),
                activities.findAllByVillageIdOrderByArabicNameAscIdAsc(villageId).stream()
                        .map(row -> new Item(row.getArabicName(), row.getEnglishName(), row.getType(), row.getDescription()))
                        .toList(),
                facilities.findAllByVillageIdOrderByArabicNameAscIdAsc(villageId).stream()
                        .map(row -> new Item(row.getArabicName(), row.getEnglishName(), row.getType(), row.getDescription()))
                        .toList(),
                population.findAllByVillageIdOrderByReferenceYearDescRecordTypeAscIdAsc(villageId).stream()
                        .map(row -> new PopulationFigure(row.getPopulationValue(), row.getReferenceYear(), row.getRecordType()))
                        .toList()
        );
    }
}
