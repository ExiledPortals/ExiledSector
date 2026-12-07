package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.charts.atlas.AtlasModifier;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.tree.AtlasBody;
import exiledsector.charts.tree.AtlasBodyArt;
import exiledsector.charts.tree.AtlasLinkPath;
import exiledsector.charts.tree.AtlasTreeBodies;
import exiledsector.charts.tree.AtlasTreeData;
import exiledsector.charts.tree.AtlasTreeNode;
import exiledsector.charts.tree.AtlasTreeType;
import exiledsector.charts.tree.ShippedAtlasTree;
import exiledsector.skills.SkillTier;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AtlasTreeDataTest {

    private static final String CHART_MODIFIERS_PATH = "data/config/exiledSector/star_chart_modifiers.csv";
    private static final Set<ChartModifier> LINES_STAR_CHARTS_ALSO_ROLL = Set.of(ChartModifier.CHART_CATALYST_PERCENT);
    private static final List<String> ANOMALIES_WITH_CHANCE_NODES = List.of("spatial_breach", "relay_network", "supply_convoy", "anomalous_debris",
            "excavation_sites", "listening_post", "magnetic_storm");
    private static final int MAX_CHANCE_NODES_PER_ANOMALY = 12;
    private static final int STAR_RAYS = 3;
    private static final double RAY_ANGLE_TOLERANCE_DEGREES = 0.5;
    private static final float BODY_CLEARANCE = 12f;
    private static final float MAX_PORT_SHARE = 0.2f;
    private static final int MIN_DERELICT_SHIPS = 5;
    private static final int MAX_DERELICT_SHIPS = 10;
    private static final String DEPOT_COLOUR = "#f0dc6e";
    private static final int DEPOT_GUARDS = 4;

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

    private static boolean isWheelCentre(AtlasTreeNode node) {
        return node.getTier() == SkillTier.NOTABLE || node.getTier() == SkillTier.KEYSTONE;
    }

    private static List<AtlasBody> convoyPorts(Map<String, AtlasBody> bodies) {
        return bodies.values().stream().filter(body -> !body.art().convoys().isEmpty()).toList();
    }

    private static List<AtlasBody> depotBodies() throws Exception {
        return ShippedAtlasTree.bodies().values().stream().filter(body -> DEPOT_COLOUR.equalsIgnoreCase(body.colour())).toList();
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
    void everyAtlasTypeButTheRootHasStarChartThemeTagsWithNoneBesideItsAncestor() throws Exception {
        List<String> violations = new ArrayList<>();
        for (AtlasTreeType type : shippedTypes().values()) {
            if (type.tags().isEmpty() && type.tier() != SkillTier.ROOT) {
                violations.add(type.id() + " has no theme tag");
            }
            for (String tag : type.tags()) {
                if (!ThemeTags.allows(tag, ThemeTagScope.STAR_CHART)) {
                    violations.add(type.id() + " lists " + tag + ", which is not a star_chart theme tag");
                }
                for (String ancestor : ThemeTags.ancestorsListedBeside(tag, type.tags())) {
                    violations.add(type.id() + " lists " + tag + " beside its ancestor " + ancestor);
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void eachAnomalyChanceTypeIsASmallNodeRaisingItsOwnAnomalysOpeningChance() throws Exception {
        Map<String, AtlasTreeType> types = shippedTypes();
        List<String> violations = new ArrayList<>();
        for (String anomalyId : ANOMALIES_WITH_CHANCE_NODES) {
            AtlasTreeType type = types.get(anomalyId + "_chance");
            if (type == null) {
                violations.add(anomalyId + " has no chance type");
            } else if (type.tier() != SkillTier.SMALL || type.effects().size() != 1
                    || !anomalyId.equals(type.effects().get(0).effect().openingChanceAnomalyId())) {
                violations.add(type.id() + " is not a small node with one line raising its anomaly's opening chance");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyAnomalyWithChanceNodesHasOneToTwelveOfThem() throws Exception {
        AtlasTreeData data = ShippedAtlasTree.load();
        List<String> violations = new ArrayList<>();
        for (String anomalyId : ANOMALIES_WITH_CHANCE_NODES) {
            long chanceNodes = data.topology().nodes().stream().filter(node -> node.type().id().equals(anomalyId + "_chance")).count();
            if (chanceNodes < 1 || chanceNodes > MAX_CHANCE_NODES_PER_ANOMALY) {
                violations.add(anomalyId + " has " + chanceNodes);
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyNotableAndKeystoneSitsOnceAtTheEndOfTwoSmallNodesOfItsOwnAnomalies() throws Exception {
        AtlasTreeData data = ShippedAtlasTree.load();
        Map<String, Integer> centresByType = new HashMap<>();
        List<String> violations = new ArrayList<>();
        for (AtlasTreeNode centre : data.topology().nodes()) {
            if (!isWheelCentre(centre)) {
                continue;
            }
            centresByType.merge(centre.type().id(), 1, Integer::sum);
            for (String smallId : leadUpOf(data, centre, violations)) {
                AtlasTreeNode small = data.node(smallId);
                if (small.getTier() != SkillTier.SMALL || !centre.getTags().containsAll(small.getTags()) || small.getTags().isEmpty()) {
                    violations.add(centre.getId() + " leads up through " + smallId + ", which is not a small node of its anomalies");
                }
            }
        }
        centresByType.forEach((type, count) -> {
            if (count != 1) {
                violations.add(type + " appears " + count + " times");
            }
        });

        assertEquals(List.of(), violations);
    }

    private static List<String> leadUpOf(AtlasTreeData data, AtlasTreeNode centre, List<String> violations) {
        List<String> path = new ArrayList<>();
        String previous = centre.getId();
        AtlasTreeNode current = centre;
        for (int step = 0; step < 2; step++) {
            String from = previous;
            List<String> onward = current.getConnectedNodeIds().stream().filter(id -> !id.equals(from)).toList();
            if (current == centre && current.getConnectedNodeIds().size() != 1 || current != centre && onward.size() != 1) {
                violations.add(current.getId() + " should have one way onward towards the highway, has " + onward);
                return path;
            }
            previous = current.getId();
            current = data.node(onward.get(0));
            path.add(current.getId());
        }
        String from = previous;
        List<String> highway = current.getConnectedNodeIds().stream().filter(id -> !id.equals(from)).toList();
        if (highway.size() != 1 || !data.node(highway.get(0)).getTags().isEmpty()) {
            violations.add(centre.getId() + "'s lead-up does not start on a highway node: " + highway);
        }
        return path;
    }

    @Test
    void theStarRaysLeaveTheStarEvenlySpaced() throws Exception {
        AtlasTreeData data = ShippedAtlasTree.load();
        AtlasTreeBodies.Body star = data.bodies().star();
        Set<String> rayEnds = new HashSet<>();
        data.topology().dependents(star.nodeId()).forEach(node -> rayEnds.add(node.getId()));
        List<Double> rayAngles = new ArrayList<>();
        for (AtlasTreeBodies.Body body : data.bodies().bodies()) {
            if (rayEnds.contains(body.nodeId())) {
                rayAngles.add(Math.toDegrees(Math.atan2(body.y() - star.y(), body.x() - star.x())));
            }
        }
        rayAngles.sort(Double::compare);
        List<String> violations = new ArrayList<>();
        if (rayAngles.size() != STAR_RAYS) {
            violations.add(rayAngles.size() + " rays");
        }
        double evenGap = 360.0 / STAR_RAYS;
        for (int ray = 0; ray < rayAngles.size(); ray++) {
            double next = ray + 1 < rayAngles.size() ? rayAngles.get(ray + 1) : rayAngles.get(0) + 360.0;
            if (Math.abs(next - rayAngles.get(ray) - evenGap) > RAY_ANGLE_TOLERANCE_DEGREES) {
                violations.add("ray " + ray + " is " + (next - rayAngles.get(ray)) + " degrees from the next");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyHighwayBodyJoinsTwoNeighboursAlongItsRing() throws Exception {
        AtlasTreeBodies bodies = ShippedAtlasTree.load().bodies();
        Map<Integer, Integer> ringLinksByBody = new HashMap<>();
        for (AtlasTreeBodies.Link link : bodies.links()) {
            if (ShippedAtlasTree.followsTheStarRing(bodies, link)) {
                ringLinksByBody.merge(link.first(), 1, Integer::sum);
                ringLinksByBody.merge(link.second(), 1, Integer::sum);
            }
        }
        List<String> violations = new ArrayList<>();
        for (AtlasTreeBodies.Body body : bodies.bodies()) {
            int ringLinks = ringLinksByBody.getOrDefault(body.index(), 0);
            if (body.highway() && ringLinks != 2) {
                violations.add(body.nodeId() + " has " + ringLinks + " ring links");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void noLinkPassesOverAnotherBody() throws Exception {
        AtlasTreeBodies bodies = ShippedAtlasTree.load().bodies();
        List<String> violations = new ArrayList<>();
        for (AtlasTreeBodies.Link link : bodies.links()) {
            if (ShippedAtlasTree.followsTheStarRing(bodies, link)) {
                continue;
            }
            AtlasTreeBodies.Body first = bodies.bodies().get(link.first());
            AtlasTreeBodies.Body second = bodies.bodies().get(link.second());
            for (AtlasTreeBodies.Body body : bodies.bodies()) {
                if (body != first && body != second && body != bodies.star()
                        && distanceToPath(body, link.path()) < body.art().size() + BODY_CLEARANCE) {
                    violations.add(first.nodeId() + "-" + second.nodeId() + " crosses " + body.nodeId());
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    private static double distanceToPath(AtlasTreeBodies.Body point, AtlasLinkPath path) {
        double nearest = Double.MAX_VALUE;
        for (int segment = 0; segment + 1 < path.size(); segment++) {
            nearest = Math.min(nearest, distanceToSegment(point, path.x(segment), path.y(segment), path.x(segment + 1), path.y(segment + 1)));
        }
        return nearest;
    }

    private static double distanceToSegment(AtlasTreeBodies.Body point, float fromX, float fromY, float toX, float toY) {
        double deltaX = toX - fromX;
        double deltaY = toY - fromY;
        double lengthSquared = deltaX * deltaX + deltaY * deltaY;
        double share = lengthSquared == 0 ? 0 : Math.max(0, Math.min(1, ((point.x() - fromX) * deltaX + (point.y() - fromY) * deltaY) / lengthSquared));
        return Math.hypot(point.x() - (fromX + share * deltaX), point.y() - (fromY + share * deltaY));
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

    @Test
    void everySupplyConvoyNodeIsAPortWithAHaulerPerConvoy() throws Exception {
        List<String> violations = new ArrayList<>();
        for (AtlasBody body : ShippedAtlasTree.bodies().values()) {
            if (body.nodeId().startsWith("supply_convoy_chance_")
                    && (body.art().convoys().isEmpty() || body.art().haulers().size() != body.art().convoys().size())) {
                violations.add(body.nodeId() + " has " + body.art().convoys().size() + " convoys and " + body.art().haulers().size() + " haulers");
            }
            if (body.art().kind() == AtlasBodyArt.Kind.FLEET) {
                violations.add(body.nodeId() + " is drawn as a fleet");
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyPortIsAtMostAFifthTheSizeOfTheBodyItsConvoysRunTo() throws Exception {
        Map<String, AtlasBody> bodies = ShippedAtlasTree.bodies();
        List<String> violations = new ArrayList<>();
        for (AtlasBody port : convoyPorts(bodies)) {
            AtlasBody destination = bodies.get(port.wheel());
            if (destination == null) {
                violations.add(port.nodeId() + " runs to no body");
            } else if (port.art().size() > destination.art().size() * MAX_PORT_SHARE) {
                violations.add(port.nodeId() + " is too large beside " + destination.nodeId());
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyConvoyWheelWithAPlanetCentreIsPopulatedUnlessItIsAHybrid() throws Exception {
        Map<String, AtlasBody> bodies = ShippedAtlasTree.bodies();
        Set<String> violations = new TreeSet<>();
        for (AtlasBody port : convoyPorts(bodies)) {
            AtlasBody destination = bodies.get(port.wheel());
            boolean hybrid = destination != null && !destination.colour().equalsIgnoreCase(port.colour());
            if (destination != null && !hybrid && destination.art().kind() == AtlasBodyArt.Kind.PLANET && destination.art().cityLights().isEmpty()) {
                violations.add(destination.nodeId());
            }
        }

        assertEquals(Set.of(), violations);
    }

    @Test
    void everyDerelictFleetHasFiveToTenShips() throws Exception {
        List<String> violations = new ArrayList<>();
        for (AtlasBody body : ShippedAtlasTree.bodies().values()) {
            int ships = body.art().hullIds().size();
            if (body.art().kind() == AtlasBodyArt.Kind.DERELICTS && (ships < MIN_DERELICT_SHIPS || ships > MAX_DERELICT_SHIPS)) {
                violations.add(body.nodeId() + " has " + ships);
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyDepotSmallNodeIsAPatrolOfOneOrTwoShips() throws Exception {
        List<String> violations = new ArrayList<>();
        for (AtlasBody patrol : depotBodies().stream().filter(body -> body.wheel() != null).toList()) {
            int ships = patrol.art().hullIds().size();
            if (patrol.art().kind() != AtlasBodyArt.Kind.PATROL || ships < 1 || ships > 2) {
                violations.add(patrol.nodeId() + " is a " + patrol.art().kind() + " of " + ships);
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyDepotNotableIsAStationOrOutpostWithFourGuards() throws Exception {
        List<String> violations = new ArrayList<>();
        for (AtlasBody notable : depotBodies().stream().filter(body -> body.wheel() == null && !body.highway()).toList()) {
            AtlasBodyArt art = notable.art();
            boolean guardedStation = art.kind() == AtlasBodyArt.Kind.STATION && art.hullIds().size() == 1 + DEPOT_GUARDS;
            boolean guardedOutpost = art.kind() == AtlasBodyArt.Kind.OUTPOST && art.hullIds().size() == DEPOT_GUARDS && !art.spritePaths().isEmpty();
            if (!guardedStation && !guardedOutpost) {
                violations.add(notable.nodeId() + " is a " + art.kind() + " with " + art.hullIds().size() + " hulls");
            }
        }

        assertEquals(List.of(), violations);
    }
}
