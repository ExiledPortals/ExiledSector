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

class SupplyConvoyAtlasTypesTest {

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
    void theSupplyConvoyNodesCarryThePlansLines() throws Exception {
        Map<String, AtlasTreeType> types = shipped();

        assertType(types, "threat_feedstock_chance", SkillTier.SMALL, new AppliedEffect(ChartModifier.CHART_CONVOY_THREAT_FEEDSTOCK_CHANCE_PERCENT, 10f));
        assertType(types, "shroud_feedstock_chance", SkillTier.SMALL, new AppliedEffect(ChartModifier.CHART_CONVOY_SHROUD_FEEDSTOCK_CHANCE_PERCENT, 10f));
        assertType(types, "phase_feedstock_chance", SkillTier.SMALL, new AppliedEffect(ChartModifier.CHART_CONVOY_PHASE_FEEDSTOCK_CHANCE_PERCENT, 10f));
        assertType(types, "feedstock_duplication", SkillTier.SMALL, new AppliedEffect(ChartModifier.CHART_CONVOY_DOUBLE_FEEDSTOCK_CHANCE_PERCENT, 25f));
        assertType(types, "additional_convoy_chance", SkillTier.SMALL, new AppliedEffect(ChartModifier.CHART_EXTRA_CONVOY_CHANCE_PERCENT, 30f));
        assertType(types, "threat_embargo", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_CONVOY_THREAT_FEEDSTOCK_CHANCE_PERCENT, 25f));
        assertType(types, "shroud_embargo", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_CONVOY_SHROUD_FEEDSTOCK_CHANCE_PERCENT, 25f));
        assertType(types, "phase_embargo", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_CONVOY_PHASE_FEEDSTOCK_CHANCE_PERCENT, 25f));
        assertType(types, "torn_holds", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_CONVOY_BREACH_FEEDSTOCK_PERCENT, 50f));
        assertType(types, "supply_lines", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_CONVOY_OFFICER_FEEDSTOCK, 1f));
        assertType(types, "bolt_hole_drop", SkillTier.NOTABLE,
                new AppliedEffect(ChartModifier.CHART_CONVOY_EXCAVATION_DELIVERY, 1f),
                new AppliedEffect(ChartModifier.CHART_CONVOY_EXCAVATION_RAID_DIFFICULTY_PERCENT, 100f),
                new AppliedEffect(ChartModifier.CHART_CONVOY_EXCAVATION_LOOT_PERCENT, 30f));
        assertType(types, "open_season", SkillTier.NOTABLE,
                new AppliedEffect(ChartModifier.CHART_HOSTILE_CONVOYS, 1f),
                new AppliedEffect(ChartModifier.CHART_CONVOY_FEEDSTOCK_PERCENT, 20f));
        assertType(types, "mixed_manifest", SkillTier.KEYSTONE,
                new AppliedEffect(ChartModifier.CHART_CONVOY_MIXED_MANIFEST, 1f),
                new AppliedEffect(ChartModifier.CHART_CONVOY_FLEET_SIZE_PERCENT, 20f));
    }
}
