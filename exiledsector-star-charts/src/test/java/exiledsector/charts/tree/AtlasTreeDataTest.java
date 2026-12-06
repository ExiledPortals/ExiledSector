package exiledsector.charts.tree;

import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.AtlasModifier;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.skills.SkillTier;
import exiledsector.skills.layout.TreeTopology;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
