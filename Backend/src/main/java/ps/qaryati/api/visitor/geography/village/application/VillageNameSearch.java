package ps.qaryati.api.visitor.geography.village.application;

import ps.qaryati.api.visitor.geography.village.api.dto.VillageSummaryResponse;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/** Normalizes Arabic and English spellings and ranks primary and alternative village names. */
final class VillageNameSearch
{
    private static final Pattern MARKS = Pattern.compile("\\p{M}+|\u0640");
    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final int MIN_TYPO_LENGTH = 4;

    /** Initializes a village name search. */
    private VillageNameSearch()
    {
    }

    /**
     * Normalizes the supplied value for the village name search operation.
     *
     * @param value the value to convert or validate
     * @return the normalize value
     */
    static String normalize(String value)
    {
        String folded = Normalizer.normalize(value, Normalizer.Form.NFKD)
                .toLowerCase(Locale.ROOT)
                .replace('ٱ', 'ا')
                .replace('ى', 'ي')
                .replace('ة', 'ه');
        String unmarked = MARKS.matcher(folded).replaceAll("");
        return SEPARATORS.matcher(unmarked).replaceAll(" ").strip();
    }

    /**
     * Ranks published village candidates by primary and alternative name matches.
     *
     * @param query the query supplied to this operation
     * @param candidates the candidates included in this operation
     * @param alternativeNames the alternative names supplied to this operation
     * @return the matching results in response order
     */
    static List<VillageSummaryResponse> rank(
            String query, List<VillageSummaryResponse> candidates, Map<UUID, List<String>> alternativeNames
    )
    {
        return candidates.stream()
                .map(village -> new RankedVillage(village, bestScore(query, village,
                        alternativeNames.getOrDefault(village.id(), List.of()))))
                .filter(match -> match.score() > 0)
                .sorted(Comparator.comparingInt(RankedVillage::score).reversed()
                        .thenComparing(match -> match.village().englishName(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(match -> match.village().id()))
                .map(RankedVillage::village)
                .toList();
    }

    /**
     * Selects the strongest score among the village’s searchable names.
     *
     * @param query the query supplied to this operation
     * @param village the village supplied to this operation
     * @param alternatives the alternatives included in this operation
     * @return the computed numeric value
     */
    private static int bestScore(String query, VillageSummaryResponse village, List<String> alternatives)
    {
        // Prefer a primary name when match quality is equal.
        int best = 2 * Math.max(score(query, village.arabicName()), score(query, village.englishName()));
        for (String name : alternatives) {
            best = Math.max(best, 2 * score(query, name) - 1);
        }
        return best;
    }

    /**
     * Scores normalized names using exact, partial, and near-spelling matches.
     *
     * @param query the query supplied to this operation
     * @param name the name used for lookup or display
     * @return the computed numeric value
     */
    private static int score(String query, String name)
    {
        String key = normalize(name);
        if (key.equals(query)) {
            return 4;
        }
        if (key.startsWith(query)) {
            return 3;
        }
        if (key.contains(query)) {
            return 2;
        }
        return query.length() >= MIN_TYPO_LENGTH && oneEditApart(query, key) ? 1 : 0;
    }

    /**
     * Tests whether two normalized strings differ by a single insertion, deletion, or substitution.
     *
     * @param query the query supplied to this operation
     * @param name the name used for lookup or display
     * @return whether the stated condition holds
     */
    private static boolean oneEditApart(String query, String name)
    {
        int difference = query.length() - name.length();
        if (Math.abs(difference) > 1) {
            return false;
        }

        int first = 0;
        int sharedLength = Math.min(query.length(), name.length());
        while (first < sharedLength && query.charAt(first) == name.charAt(first)) {
            first++;
        }

        if (difference == 0) {
            int second = first + 1;
            if (query.regionMatches(second, name, second, sharedLength - second)) {
                return true;
            }
            int afterSwap = second + 1;
            return query.charAt(first) == name.charAt(second)
                    && query.charAt(second) == name.charAt(first)
                    && query.regionMatches(afterSwap, name, afterSwap, sharedLength - afterSwap);
        }

        String shorter = difference < 0 ? query : name;
        String longer = difference < 0 ? name : query;
        return shorter.regionMatches(first, longer, first + 1, shorter.length() - first);
    }

    /**
     * One village and its score for the current normalized query.
     *
     * @param village the village supplied to this operation
     * @param score the score supplied to this operation
     */
    private record RankedVillage(VillageSummaryResponse village, int score)
    {
    }
}
