package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.skills.ExoshipNodes;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.decoration.Decoration;
import exiledsector.skills.decoration.Decorations;
import exiledsector.skills.loader.DecorationLoader;
import exiledsector.skills.loader.SkillTreeLoader;
import exiledsector.skills.loader.TreeVolumeFilter;
import exiledsector.skills.loader.WormholePairValidator;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.radius.NodeRadii;
import exiledsector.skills.radius.NodeRadiusCache;
import exiledsector.skills.radius.RadiusSize;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.VolumeToggles;
import exiledsector.testkit.TestGame;
import exiledsector.ui.hyperspace.HyperspaceAnchor;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class SkillTreeDataTest {

    private static JSONObject treeJson;
    private static Decorations decorations;

    @BeforeAll
    static void loadTree() throws Exception {
        treeJson = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(RealSkillData.TREE_FILE));
        decorations = DecorationLoader.parse(treeJson, RealSkillData.TREE_FILE.toString(), SkillTags::isVolume);
        NodeRadii.register(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(NodeRadii.DATA_PATH)));
        RealSkillData.load();
    }

    private static List<SkillNode> nodes() {
        return SkillTree.topology().sortedById();
    }

    @Test
    void everyLinkNamesAnExistingNodeThatListsItBackAndNoLinkJoinsTwoRoots() {
        List<String> violations = new ArrayList<>();
        for (SkillNode node : nodes()) {
            for (String connectedId : node.getConnectedNodeIds()) {
                SkillNode other = SkillTree.get(connectedId);
                if (other == null) {
                    violations.add(node.getId() + " -> " + connectedId + " (missing node)");
                } else if (!other.getConnectedNodeIds().contains(node.getId())) {
                    violations.add(node.getId() + " -> " + connectedId + " (listed on one side only, so never drawn)");
                } else if (node.getType().getTier() == SkillTier.ROOT && other.getType().getTier() == SkillTier.ROOT) {
                    violations.add(node.getId() + " -> " + connectedId + " (joins two roots, so never drawn)");
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyConnectorCurveAndHiddenConnectorSitsOnALinkedPairOfExistingNodes() throws Exception {
        List<String> violations = new ArrayList<>();
        for (String key : List.of("connectorCurves", "hiddenConnectors")) {
            JSONArray entries = treeJson.optJSONArray(key);
            for (int index = 0; entries != null && index < entries.length(); index++) {
                String firstId = entries.getJSONObject(index).getString("a");
                String secondId = entries.getJSONObject(index).getString("b");
                SkillNode first = SkillTree.get(firstId);
                SkillNode second = SkillTree.get(secondId);
                if (first == null || second == null) {
                    violations.add(key + " " + firstId + " | " + secondId + " (missing node)");
                } else if (!first.getConnectedNodeIds().contains(secondId) && !second.getConnectedNodeIds().contains(firstId)) {
                    violations.add(key + " " + firstId + " | " + secondId + " (not linked)");
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everySubroutineSocketAndStableLocationIsACoreNodeReachableFromTheRootsWithoutAWormhole() {
        Set<String> reachedIds = new TreeSet<>();
        ArrayDeque<SkillNode> frontier = new ArrayDeque<>(nodes().stream().filter(node -> node.getType().getTier() == SkillTier.ROOT).toList());
        while (!frontier.isEmpty()) {
            SkillNode node = frontier.poll();
            if (node.getType().getTier().isWormhole() || !reachedIds.add(node.getId())) {
                continue;
            }
            node.getConnectedNodeIds().stream().map(SkillTree::get).filter(Objects::nonNull).forEach(frontier::add);
        }
        List<String> stranded = nodes().stream().filter(node -> node.getType().getTier().holdsItem())
                .filter(node -> !reachedIds.contains(node.getId()) || !node.getTags().contains(SkillTags.CORE_VOLUME)).map(SkillNode::getId).toList();

        assertEquals(List.of(), stranded);
        assertEquals(6, nodes().stream().filter(node -> node.getType().getTier() == SkillTier.STABLE_LOCATION).count());
    }

    @Test
    void everyWormholeIsPairedWithAnExistingWormholeThatPairsBack() {
        assertEquals(List.of(), WormholePairValidator.findIssues(nodes()));
    }

    @Test
    void everyNodeAndDecorationCarriesExactlyOneVolumeTag() throws Exception {
        List<String> violations = new ArrayList<>();
        JSONArray rawNodes = treeJson.getJSONArray("nodes");
        for (int index = 0; index < rawNodes.length(); index++) {
            JSONObject node = rawNodes.getJSONObject(index);
            JSONArray tags = node.optJSONArray("tags");
            List<String> volumes = new ArrayList<>();
            for (int tagIndex = 0; tags != null && tagIndex < tags.length(); tagIndex++) {
                if (SkillTags.isVolume(tags.getString(tagIndex))) {
                    volumes.add(tags.getString(tagIndex));
                }
            }
            if (volumes.size() != 1) {
                violations.add("node " + node.optString("id") + " has volume tags " + volumes);
            }
        }
        List<Decoration> everyDecoration = Stream.of(decorations.stars(), decorations.images(), decorations.ringBelts(), decorations.threatUnits(),
                decorations.serpents(), decorations.shroudedMaws(), decorations.hypershunts()).<Decoration>flatMap(List::stream).toList();
        if (everyDecoration.isEmpty()) {
            violations.add("the tree has no decorations");
        }
        for (Decoration decoration : everyDecoration) {
            List<String> volumes = decoration.getTags().stream().filter(SkillTags::isVolume).toList();
            if (volumes.size() != 1) {
                violations.add(decoration.getClass().getSimpleName() + " " + decoration.getId() + " has volume tags " + volumes);
            }
        }
        assertEquals(List.of(), violations);
    }

    private static SkillTreeLoader.ParsedTree parsedTree() {
        try (TestGame game = TestGame.open()) {
            when(game.settings().loadJSON(anyString())).thenReturn(treeJson);
            return SkillTreeLoader.loadAll(SkillTree.getAllTypes());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void switchingAToggledVolumeOffStrandsNothingAndLeavesNoHalfWormholes() {
        SkillTreeLoader.ParsedTree tree = parsedTree();
        List<String> violations = new ArrayList<>();
        for (Set<String> volume : VolumeToggles.TOGGLED_VOLUMES) {
            SkillTreeLoader.ParsedTree filtered = TreeVolumeFilter.apply(tree, volume);
            Map<String, SkillNode> byId = new HashMap<>();
            filtered.nodes.forEach(node -> byId.put(node.getId(), node));
            for (SkillNode node : filtered.nodes) {
                for (String other : node.getConnectedNodeIds()) {
                    if (!byId.containsKey(other)) {
                        violations.add(volume + " off: " + node.getId() + " still links to missing " + other);
                    }
                }
                if (node.getPairedNodeId() != null && !byId.containsKey(node.getPairedNodeId())) {
                    violations.add(volume + " off: wormhole " + node.getId() + " lost its pair " + node.getPairedNodeId());
                }
            }
            Set<String> reached = TreeReachability.fromRootsAndExits(filtered.nodes, node -> true);
            for (SkillNode node : filtered.nodes) {
                if (!reached.contains(node.getId())) {
                    violations.add(volume + " off: " + node.getId() + " can no longer be reached from any root or wormhole exit");
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void theShippedRadiiAreNestedAndEachSizeReachesFurther() {
        NodeRadiusCache cache = SkillTree.radii();
        int largeTotal = 0;
        int extraLargeTotal = 0;
        List<String> violations = new ArrayList<>();
        for (SkillNode node : nodes()) {
            Set<String> large = cache.nodeIdsWithin(node.getId(), RadiusSize.LARGE);
            Set<String> extraLarge = cache.nodeIdsWithin(node.getId(), RadiusSize.EXTRA_LARGE);
            if (!extraLarge.containsAll(large)) {
                violations.add("radii not nested around " + node.getId());
            }
            largeTotal += large.size();
            extraLargeTotal += extraLarge.size();
        }
        if (largeTotal == 0 || extraLargeTotal <= largeTotal) {
            violations.add("large radii reach " + largeTotal + " nodes in all, extra large " + extraLargeTotal);
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyVolumeWithNodesHasAStarOrNebulaOnTheHyperspaceMap() {
        List<HyperspaceAnchor> anchors = HyperspaceAnchor.collect(decorations);
        Set<String> violations = new TreeSet<>();
        for (SkillNode node : nodes()) {
            String volume = node.getVolume();
            if (volume != null && !ExoshipNodes.isCarried(node) && anchors.stream().noneMatch(anchor -> anchor.volume().equals(volume))) {
                violations.add(volume + " has no hyperspace anchor");
            }
        }
        assertEquals(List.of(), List.copyOf(violations));
    }

    @Test
    void everyWormholeEndIsTaggedWithTheVolumeOfTheStarItSitsBeside() {
        List<HyperspaceAnchor> anchors = HyperspaceAnchor.collect(decorations);
        List<String> violations = new ArrayList<>();
        for (SkillNode node : nodes()) {
            if (node.getPairedNodeId() == null || ExoshipNodes.isCarried(node)) {
                continue;
            }
            HyperspaceAnchor nearest = null;
            float nearestDistanceSquared = Float.POSITIVE_INFINITY;
            for (HyperspaceAnchor anchor : anchors) {
                float dx = anchor.x() - node.getOffsetX();
                float dy = anchor.y() - node.getOffsetY();
                if (dx * dx + dy * dy < nearestDistanceSquared) {
                    nearestDistanceSquared = dx * dx + dy * dy;
                    nearest = anchor;
                }
            }
            if (nearest != null && !nearest.volume().equals(node.getVolume())) {
                violations.add(node.getId() + " is tagged " + node.getVolume() + " but sits beside " + nearest.id() + " (" + nearest.volume() + ")");
            }
        }
        assertEquals(List.of(), violations);
    }
}
