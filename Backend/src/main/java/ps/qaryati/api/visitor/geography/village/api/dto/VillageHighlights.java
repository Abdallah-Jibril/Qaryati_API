package ps.qaryati.api.visitor.geography.village.api.dto;

import java.util.List;

/**
 * Public records grouped by section in a village profile.
 *
 * @param landmarks notable places and buildings
 * @param heritageItems traditional food, crafts, and other heritage
 * @param economicActivities agriculture, trades, and other local activities
 * @param publicFacilities schools, health services, and other facilities
 */
public record VillageHighlights(
        List<Item> landmarks,
        List<Item> heritageItems,
        List<Item> economicActivities,
        List<Item> publicFacilities
) {
    /**
     * The public description of a place or activity.
     *
     * @param arabicName the Arabic display name
     * @param englishName the English display name, when available
     * @param type the category within the section
     * @param description the recorded public description
     */
    public record Item(String arabicName, String englishName, String type, String description) {}
}
