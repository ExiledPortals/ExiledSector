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

class StellarFlaresAtlasTypesTest {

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
    void theStellarFlaresNodesCarryThePlansLines() throws Exception {
        Map<String, AtlasTreeType> types = shipped();

        assertType(types, "stellar_flares_chance", SkillTier.SMALL, new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_CHANCE_PERCENT, 8f));
        assertType(types, "flare_hull_items", SkillTier.SMALL, new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_HULL_ITEM_PERCENT, 10f));
        assertType(types, "solar_maximum", SkillTier.NOTABLE,
                new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_LUCKY_MODIFIERS, 1f),
                new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_FLARE_FREQUENCY_MULT, 50f));
        assertType(types, "tempered_light", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_LUCKY_IMPLICITS, 1f));
        assertType(types, "golden_hour", SkillTier.NOTABLE, new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_LUCKY_ROLLS, 4f));
        assertType(types, "sunstruck_convoy", SkillTier.NOTABLE,
                new AppliedEffect(ChartModifier.CHART_CONVOY_SUNSTRUCK, 1f),
                new AppliedEffect(ChartModifier.CHART_CONVOY_SUNSTRUCK_COMBAT_READINESS_PERCENT, -20f));
        assertType(types, "perfect_light", SkillTier.KEYSTONE,
                new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_ALL_LUCKY, 1f),
                new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_HULL_ITEM_PERCENT, -40f));
    }
}
