package exiledsector.ui.atlas;

import exiledsector.ui.SearchQuery;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public class TermSearch<K> implements SearchQuery {

    static final float DIM_ALPHA = 0.2f;
    private static final String TERM_SEPARATOR = "\n";

    private Map<K, String> termsByKey = Map.of();
    private String query = "";
    private String needle = "";
    private Predicate<K> focusedKeys;
    private Set<K> matchedKeys = Set.of();
    private List<K> matchOrder = List.of();
    private int nextMatchIndex;

    public void index(Map<K, ? extends Collection<String>> searchTerms) {
        Map<K, String> indexed = new LinkedHashMap<>();
        searchTerms.forEach((key, terms) -> indexed.put(key, lowered(String.join(TERM_SEPARATOR, terms))));
        termsByKey = indexed;
        refreshMatches();
    }

    @Override
    public String getQuery() {
        return query;
    }

    @Override
    public void setQuery(String query) {
        String entered = query == null ? "" : query;
        if (!entered.equals(this.query)) {
            this.query = entered;
            needle = lowered(entered.strip());
            refreshMatches();
        }
    }

    public void focus(Predicate<K> focusedKeys) {
        this.focusedKeys = focusedKeys;
        refreshMatches();
    }

    public void clearFocus() {
        focusedKeys = null;
        refreshMatches();
    }

    public boolean isActive() {
        return focusedKeys != null || !needle.isEmpty();
    }

    public boolean matches(K key) {
        return matchedKeys.contains(key);
    }

    public float alpha(K key) {
        return !isActive() || matches(key) ? 1f : DIM_ALPHA;
    }

    public float linkAlpha(K from, K to) {
        return !isActive() || (matches(from) && matches(to)) ? 1f : DIM_ALPHA;
    }

    public float backgroundAlpha() {
        return isActive() ? DIM_ALPHA : 1f;
    }

    public K nextMatch() {
        if (matchOrder.isEmpty()) {
            return null;
        }
        int index = nextMatchIndex % matchOrder.size();
        nextMatchIndex = index + 1;
        return matchOrder.get(index);
    }

    private void refreshMatches() {
        nextMatchIndex = 0;
        List<K> found = new ArrayList<>();
        if (isActive()) {
            termsByKey.forEach((key, terms) -> {
                boolean inFocus = focusedKeys == null || focusedKeys.test(key);
                boolean matchesText = needle.isEmpty() || terms.contains(needle);
                if (inFocus && matchesText) {
                    found.add(key);
                }
            });
        }
        matchOrder = List.copyOf(found);
        matchedKeys = new LinkedHashSet<>(found);
    }

    private static String lowered(String text) {
        return text.toLowerCase(Locale.ROOT);
    }
}
