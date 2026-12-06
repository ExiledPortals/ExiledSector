package exiledsector.charts.tree;

import exiledsector.ProjectFiles;
import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.AtlasModifier;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.skills.SkillTier;
import exiledsector.skills.layout.TreeTopology;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtlasTreeDataTest {

    @Test
    void typesReadTheirTierEffectsFlavourAndTagsAndSkipUnknownEffects() {
        Map<String, AtlasTreeType> types = AtlasTreeFixtures.types(AtlasTreeFixtures.TYPES);

        AtlasTreeType salvage = types.get("salvage");
        assertEquals(SkillTier.SMALL, salvage.tier());
        assertEquals(1, salvage.effects().size());
        assertEquals(ChartModifier.CHART_ITEM_PERCENT, salvage.effects().get(0).effect());
        assertEquals(10f, salvage.effects().get(0).value());
        assertEquals(List.of(), salvage.atlasEffects());
        AtlasTreeType hoard = types.get("hoard");
        assertEquals(SkillTier.NOTABLE, hoard.tier());
        assertEquals(List.of(), hoard.effects());
        assertEquals(List.of(new AtlasEffects.Line(AtlasModifier.ATLAS_VISIBILITY_LANES, 1f)), hoard.atlasEffects());
        assertEquals("Crates everywhere.", hoard.flavour());
        assertEquals(List.of("loot"), hoard.tags());
        assertEquals(SkillTier.ROOT, types.get("gate").tier());
    }

    @Test
    void nodesTakeTheirVolumeFromTheDeclaredVolumesOnly() {
        AtlasTreeData data = AtlasTreeFixtures.data();

        assertEquals("salvors", data.node("a").getVolume());
        assertEquals("far_reach", data.node("e").getVolume());
        assertNull(data.node("root").getVolume());
        assertEquals("salvors", data.decorations().stars().get(0).getVolume());
    }

    @Test
    void theTopologyKnowsTheRootWormholePairsCurvesAndHiddenConnectors() {
        TreeTopology<AtlasTreeNode> topology = AtlasTreeFixtures.data().topology();

        assertEquals(List.of("root"), topology.roots().stream().map(AtlasTreeNode::getId).toList());
        assertEquals(1, topology.wormholePairs().size());
        assertTrue(topology.connectors().stream().noneMatch(connector -> connector.from().getId().startsWith("w")
                && connector.to().getId().startsWith("w")));
        assertNotNull(topology.connectors().stream().filter(connector -> connector.curve() != null).findFirst().orElse(null));
    }

    @Test
    void aNodeOfAnUnknownTypeIsSkipped() {
        AtlasTreeData data = AtlasTreeFixtures.parse(AtlasTreeFixtures.TYPES,
                "{ \"nodes\": [ { \"id\": \"root\", \"type\": \"gate\" }, { \"id\": \"lost\", \"type\": \"missing\" } ] }");

        assertNotNull(data.node("root"));
        assertNull(data.node("lost"));
    }

    @Test
    void aTypeWithAnUnknownTierIsSkippedInsteadOfFailingTheLoad() {
        Map<String, AtlasTreeType> types = AtlasTreeFixtures.types(
                "{ \"skillTypes\": [ { \"id\": \"gate\", \"tier\": \"ROOT\" }, { \"id\": \"odd\", \"tier\": \"notable\" } ] }");

        assertNotNull(types.get("gate"));
        assertNull(types.get("odd"));
    }

    @Test
    void everyShippedAtlasTypeButTheRootHasStarChartThemeTagsWithNoneBesideItsAncestor() throws Exception {
        JSONObject types = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(AtlasTreeData.TYPES_PATH));
        Map<String, AtlasTreeType> typesById = AtlasTreeData.parseTypes(types);
        JSONArray typeRows = types.getJSONArray("skillTypes");
        List<String> problems = new ArrayList<>();

        for (int i = 0; i < typeRows.length(); i++) {
            AtlasTreeType type = typesById.get(typeRows.getJSONObject(i).getString("id"));
            if (type.tags().isEmpty() && type.tier() != SkillTier.ROOT) {
                problems.add(type.id() + " has no theme tag");
            }
            for (String tag : type.tags()) {
                if (!ThemeTags.allows(tag, ThemeTagScope.STAR_CHART)) {
                    problems.add(type.id() + " lists " + tag + ", which is not a star_chart theme tag");
                }
                for (String ancestor : ThemeTags.ancestorsListedBeside(tag, type.tags())) {
                    problems.add(type.id() + " lists " + tag + " beside its ancestor " + ancestor);
                }
            }
        }

        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void eachAnomalyChanceTypeIsASmallNodeAddingEightPointsToItsOwnAnomalysOpeningChance() throws Exception {
        Map<String, AtlasTreeType> types = AtlasTreeData.parseTypes(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(AtlasTreeData.TYPES_PATH)));

        for (String anomalyId : List.of("spatial_breach", "relay_network", "supply_convoy", "anomalous_debris", "excavation_sites", "listening_post")) {
            AtlasTreeType type = types.get(anomalyId + "_chance");
            assertNotNull(type, anomalyId);
            assertEquals(SkillTier.SMALL, type.tier(), anomalyId);
            assertEquals(1, type.effects().size(), anomalyId);
            assertEquals(anomalyId, type.effects().get(0).effect().openingChanceAnomalyId());
            assertEquals(8f, type.effects().get(0).value(), anomalyId);
        }
        assertEquals("Depot Chance", types.get("listening_post_chance").name());
    }

    @Test
    void theShippedAtlasTreeLoadsWithARoot() throws Exception {
        JSONObject types = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(AtlasTreeData.TYPES_PATH));
        JSONObject tree = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(AtlasTreeData.TREE_PATH));

        AtlasTreeData data = AtlasTreeData.parse(types, tree, null);

        assertFalse(data.topology().roots().isEmpty());
        for (AtlasTreeNode node : data.topology().nodes()) {
            for (String connectedId : node.getConnectedNodeIds()) {
                AtlasTreeNode other = data.node(connectedId);
                assertNotNull(other, node.getId() + " connects to missing " + connectedId);
                assertTrue(other.getConnectedNodeIds().contains(node.getId()), node.getId() + " and " + connectedId + " connect one way only");
            }
        }
    }
}
