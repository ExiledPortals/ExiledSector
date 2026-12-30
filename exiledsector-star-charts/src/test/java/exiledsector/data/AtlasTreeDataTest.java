package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.charts.atlas.AtlasModifier;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.tree.AtlasTreeData;
import exiledsector.charts.tree.AtlasTreeNode;
import exiledsector.charts.tree.AtlasTreeType;
import exiledsector.charts.tree.ShippedAtlasTree;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AtlasTreeDataTest {

    private static final String CHART_MODIFIERS_PATH = "data/config/exiledSector/star_chart_modifiers.csv";
    private static final Set<ChartModifier> LINES_STAR_CHARTS_ALSO_ROLL = Set.of(ChartModifier.CHART_CATALYST_PERCENT);

    private static Map<String, AtlasTreeType> shippedTypes() throws Exception {
        return AtlasTreeData.parseTypes(ShippedAtlasTree.typesJson());
    }

    private static List<JSONObject> rowsOf(JSONObject json, String arrayKey) throws Exception {
        JSONArray array = json.getJSONArray(arrayKey);
        List<JSONObject> rows = new ArrayList<>();
        for (int index = 0; index < array.length(); index++) {
            rows.add(array.getJSONObject(index));
        }
        return rows;
    }

    @Test
    void everyEffectAnAtlasTypeNamesIsAChartOrAtlasModifier() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject type : rowsOf(ShippedAtlasTree.typesJson(), "skillTypes")) {
            JSONArray effects = type.optJSONArray("effects");
            for (int index = 0; effects != null && index < effects.length(); index++) {
                String effectName = effects.getJSONObject(index).optString("effect");
                if (ChartModifier.byNameOrNull(effectName) == null && AtlasModifier.byNameOrNull(effectName) == null) {
                    violations.add(type.optString("id") + " names " + effectName);
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyTreeNodeNamesAKnownType() throws Exception {
        AtlasTreeData data = ShippedAtlasTree.load();
        List<String> violations = new ArrayList<>();
        for (JSONObject node : rowsOf(ShippedAtlasTree.treeJson(), "nodes")) {
            if (data.node(node.getString("id")) == null) {
                violations.add(node.getString("id") + " has unknown type " + node.optString("type"));
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theTreeHasARootAndEveryConnectionIsTwoWay() throws Exception {
        AtlasTreeData data = ShippedAtlasTree.load();
        List<String> violations = new ArrayList<>();
        if (data.topology().roots().isEmpty()) {
            violations.add("no root");
        }
        for (AtlasTreeNode node : data.topology().nodes()) {
            for (String connectedId : node.getConnectedNodeIds()) {
                AtlasTreeNode other = data.node(connectedId);
                if (other == null) {
                    violations.add(node.getId() + " connects to missing " + connectedId);
                } else if (!other.getConnectedNodeIds().contains(node.getId())) {
                    violations.add(node.getId() + " and " + connectedId + " connect one way only");
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyNodeCanBeReachedFromTheStar() throws Exception {
        AtlasTreeData data = ShippedAtlasTree.load();
        AtlasTreeNode root = data.topology().roots().get(0);
        Set<String> reached = new HashSet<>(Set.of(root.getId()));
        Deque<String> frontier = new ArrayDeque<>(reached);
        while (!frontier.isEmpty()) {
            for (AtlasTreeNode neighbour : data.topology().dependents(frontier.pop())) {
                if (reached.add(neighbour.getId())) {
                    frontier.add(neighbour.getId());
                }
            }
        }
        List<String> unreached = data.topology().nodes().stream().map(AtlasTreeNode::getId).filter(id -> !reached.contains(id)).sorted().toList();

        assertEquals(List.of(), unreached);
    }

    @Test
    void everyTreeNodeHasABodyAndEveryBodyANode() throws Exception {
        Set<String> nodeIds = new TreeSet<>();
        ShippedAtlasTree.load().topology().nodes().forEach(node -> nodeIds.add(node.getId()));
        Set<String> bodyIds = new TreeSet<>(ShippedAtlasTree.bodies().keySet());
        List<String> violations = new ArrayList<>();
        nodeIds.stream().filter(id -> !bodyIds.contains(id)).forEach(id -> violations.add(id + " has no body"));
        bodyIds.stream().filter(id -> !nodeIds.contains(id)).forEach(id -> violations.add(id + " has no node"));

        assertEquals(List.of(), violations);
    }

    @Test
    void theLinesAtlasTypesGrantNeverRollOnStarCharts() throws Exception {
        Set<String> treeLines = new TreeSet<>();
        for (AtlasTreeType type : shippedTypes().values()) {
            type.effects().stream().map(line -> line.effect()).filter(effect -> !LINES_STAR_CHARTS_ALSO_ROLL.contains(effect))
                    .forEach(effect -> treeLines.add(effect.name()));
        }
        List<String> violations = new ArrayList<>();
        JSONArray rows = ProjectFiles.csvRows(CHART_MODIFIERS_PATH);
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String lines = row.optString("lines");
            treeLines.stream().filter(line -> lines.contains(line + ":")).forEach(line -> violations.add(row.optString("id") + " rolls " + line));
        }

        assertEquals(List.of(), violations);
    }
}
