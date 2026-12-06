package exiledsector.charts.tree;

import exiledsector.ProjectFiles;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.skills.SkillTier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class StormFrontAtlasTypesTest {

    private static Map<String, AtlasTreeType> shipped() throws Exception {
        return AtlasTreeData.parseTypes(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(AtlasTreeData.TYPES_PATH)));
    }

    private static void assertType(Map<String, AtlasTreeType> types, String typeId, SkillTier tier, AppliedEffect... effects) {
        AtlasTreeType type = types.get(typeId);
        assertNotNull(type, typeId);
        assertEquals(tier, type.tier(), typeId);
        assertEquals(List.of(effects), type.effects(), typeId);
    }

    @Test
    void theStormFrontNodesCarryThePlansLines() throws Exception {
        Map<String, AtlasTreeType> types = shipped();

        assertType(types, "storm_front_chance", SkillTier.SMALL, new AppliedEffect(ChartModifier.CHART_STORM_FRONT_CHANCE_PERCENT, 8f));
        assertType(types, "storm_item_quantity", SkillTier.SMALL, new AppliedEffect(ChartModifier.CHART_STORM_FRONT_LOOT_QUANTITY_PERCENT, 15f));
        assertType(types, "storm_front_size", SkillTier.SMALL, new AppliedEffect(ChartModifier.CHART_STORM_FRONT_SIZE_PERCENT, 20f));
        assertType(types, "lightning_rod", SkillTier.NOTABLE,
                new AppliedEffect(ChartModifier.CHART_STORM_STRIKE_FREQUENCY_PERCENT, 50f),
                new AppliedEffect(ChartModifier.CHART_STORM_FRONT_LOOT_QUANTITY_PERCENT, 30f));
        assertType(types, "supercell", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_STORM_FRONT_SIZE_PERCENT, 100f));
        assertType(types, "eye_of_the_storm", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_STORM_FRONT_HELD_SPEED_PERCENT, 80f));
        assertType(types, "redacted_front", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_STORM_FRONT_REDACTED_FRIGATES, 10f));
        assertType(types, "captured_front", SkillTier.NOTABLE,
                new AppliedEffect(ChartModifier.CHART_STORM_FRONT_CAPTURED, 1f),
                new AppliedEffect(ChartModifier.CHART_STORM_FRONT_CAPTURED_IMMUTABLE_CHANCE_PERCENT, 10f));
        assertType(types, "solar_front", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_STORM_FRONT_LUCKY_BIOME_MODIFIERS, 1f));
        assertType(types, "thunder_duel", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_STORM_FRONT_OFFICER_EXTRA_REWARDS, 1f));
    }
}
