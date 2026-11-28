package ps.qaryati.api.geography.village.application;

import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

final class VillageNameSearch
{
    private static final Pattern MARKS = Pattern.compile("\\p{M}+|\u0640");
    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final int MIN_TYPO_LENGTH = 4;

    private VillageNameSearch()
    {
    }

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

    private static int bestScore(String query, VillageSummaryResponse village, List<String> alternatives)
    {
        // Prefer a primary name when match quality is equal.
        int best = 2 * Math.max(score(query, village.arabicName()), score(query, village.englishName()));
        for (String name : alternatives) {
            best = Math.max(best, 2 * score(query, name) - 1);
        }
        return best;
    }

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

    private record RankedVillage(VillageSummaryResponse village, int score)
    {
    }
}
