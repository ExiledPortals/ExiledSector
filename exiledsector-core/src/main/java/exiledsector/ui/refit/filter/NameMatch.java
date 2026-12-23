package exiledsector.ui.refit.filter;

import java.util.List;
import java.util.Locale;

final class NameMatch {

    static final int NO_MATCH = 0;
    private static final int CHARACTER_POINTS = 1;
    private static final int RUN_POINTS = 2;
    private static final int WORD_START_POINTS = 2;
    private static final int CONTAINED_POINTS_PER_CHARACTER = 4;
    private static final int PREFIX_POINTS_PER_CHARACTER = 1;
    private static final int GOOD_POINTS_PER_CHARACTER = 2;

    private NameMatch() {
    }

    static int bestScore(String query, String name, List<String> designNames) {
        int best = score(query, name);
        for (String designName : designNames) {
            best = Math.max(best, score(query, designName));
        }
        return best;
    }

    static boolean matches(String query, String name, List<String> designNames) {
        String trimmed = query.trim();
        return trimmed.isEmpty() || bestScore(trimmed, name, designNames) >= goodScore(trimmed);
    }

    static int goodScore(String query) {
        return GOOD_POINTS_PER_CHARACTER * letterCount(query);
    }

    static int score(String query, String text) {
        if (text == null || text.isEmpty()) {
            return NO_MATCH;
        }
        String needle = query.trim().toLowerCase(Locale.ROOT);
        String haystack = text.toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) {
            return NO_MATCH;
        }
        int containedAt = haystack.indexOf(needle);
        if (containedAt >= 0) {
            int letters = letterCount(needle);
            return CONTAINED_POINTS_PER_CHARACTER * letters + (containedAt == 0 ? PREFIX_POINTS_PER_CHARACTER * letters : 0);
        }
        int total = 0;
        for (String word : needle.split("\\s+")) {
            int wordScore = Math.max(subsequenceScore(word, haystack, true), subsequenceScore(word, haystack, false));
            if (wordScore == NO_MATCH) {
                return NO_MATCH;
            }
            total += wordScore;
        }
        return total;
    }

    private static int subsequenceScore(String word, String haystack, boolean preferWordStarts) {
        int points = 0;
        int searchFrom = 0;
        int previousMatch = -2;
        for (int index = 0; index < word.length(); index++) {
            char wanted = word.charAt(index);
            int matchAt = preferWordStarts ? nextMatch(haystack, wanted, searchFrom, previousMatch) : haystack.indexOf(wanted, searchFrom);
            if (matchAt < 0) {
                return NO_MATCH;
            }
            points += CHARACTER_POINTS;
            if (matchAt == previousMatch + 1) {
                points += RUN_POINTS;
            } else if (startsWord(haystack, matchAt)) {
                points += WORD_START_POINTS;
            }
            previousMatch = matchAt;
            searchFrom = matchAt + 1;
        }
        return points;
    }

    private static int nextMatch(String haystack, char wanted, int searchFrom, int previousMatch) {
        int firstAt = haystack.indexOf(wanted, searchFrom);
        if (firstAt < 0 || firstAt == previousMatch + 1 || startsWord(haystack, firstAt)) {
            return firstAt;
        }
        for (int candidate = haystack.indexOf(wanted, firstAt + 1); candidate >= 0; candidate = haystack.indexOf(wanted, candidate + 1)) {
            if (startsWord(haystack, candidate)) {
                return candidate;
            }
        }
        return firstAt;
    }

    private static boolean startsWord(String text, int index) {
        return index == 0 || !Character.isLetterOrDigit(text.charAt(index - 1));
    }

    private static int letterCount(String text) {
        int letters = 0;
        for (int index = 0; index < text.length(); index++) {
            if (!Character.isWhitespace(text.charAt(index))) {
                letters++;
            }
        }
        return letters;
    }
}
