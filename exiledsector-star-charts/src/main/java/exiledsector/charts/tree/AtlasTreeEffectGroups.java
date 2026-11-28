package exiledsector.charts.tree;

import exiledsector.charts.anomaly.ChartAnomalies;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

public final class AtlasTreeEffectGroups {

    public record Group(List<String> anomalyIds, AtlasTreeEffects effects) {

        public Group {
            anomalyIds = List.copyOf(anomalyIds);
        }

        public boolean everyChart() {
            return anomalyIds.isEmpty();
        }
    }

    private static final Comparator<List<String>> GROUP_ORDER = Comparator.<List<String>>comparingInt(List::size)
            .thenComparing(ids -> String.join("+", ids));

    private AtlasTreeEffectGroups() {
    }

    public static List<Group> of(Collection<AtlasTreeNode> allocatedNodes) {
        Map<List<String>, List<AtlasTreeType>> typesByAnomalies = new LinkedHashMap<>();
        for (AtlasTreeNode node : allocatedNodes) {
            if (node == null || node.type() == null) {
                continue;
            }
            typesByAnomalies.computeIfAbsent(anomalyIdsOf(node), ids -> new ArrayList<>()).add(node.type());
        }
        List<Group> groups = new ArrayList<>();
        typesByAnomalies.entrySet().stream()
                .map(entry -> new Group(entry.getKey(), AtlasTreeEffects.summedOver(entry.getValue())))
                .filter(group -> !group.effects().isEmpty())
                .sorted(Comparator.comparing(Group::anomalyIds, GROUP_ORDER))
                .forEach(groups::add);
        return groups;
    }

    static List<String> anomalyIdsOf(AtlasTreeNode node) {
        TreeSet<String> anomalyIds = new TreeSet<>();
        for (String tag : node.getTreeTags().tags()) {
            if (tag != null && ChartAnomalies.byId(tag) != null) {
                anomalyIds.add(tag);
            }
        }
        return List.copyOf(anomalyIds);
    }
}
