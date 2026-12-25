package exiledsector.ui.atlas.tree;

import exiledsector.ui.atlas.TermSearch;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

final class AtlasTreeSearch extends TermSearch<String> {

    record Entry(String nodeId, Collection<String> anomalyTags, Collection<String> terms) {
    }

    private Map<String, Set<String>> anomaliesByNodeId = Map.of();
    private Set<String> focusedAnomalies = Set.of();

    void index(Collection<Entry> entries) {
        Map<String, Collection<String>> terms = new LinkedHashMap<>();
        Map<String, Set<String>> anomalies = new LinkedHashMap<>();
        for (Entry entry : entries) {
            terms.put(entry.nodeId(), entry.terms());
            anomalies.put(entry.nodeId(), Set.copyOf(entry.anomalyTags()));
        }
        anomaliesByNodeId = anomalies;
        index(terms);
    }

    void focusAnomalies(Set<String> anomalyIds) {
        Set<String> focus = anomalyIds == null ? Set.of() : Set.copyOf(anomalyIds);
        if (focus.equals(focusedAnomalies)) {
            return;
        }
        focusedAnomalies = focus;
        if (focus.isEmpty()) {
            clearFocus();
        } else {
            focus(this::inFocusedAnomaly);
        }
    }

    private boolean inFocusedAnomaly(String nodeId) {
        return anomaliesByNodeId.getOrDefault(nodeId, Set.of()).stream().anyMatch(focusedAnomalies::contains);
    }
}
