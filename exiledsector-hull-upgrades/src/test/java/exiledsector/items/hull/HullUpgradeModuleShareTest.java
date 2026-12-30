package exiledsector.items.hull;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.ItemStore;
import exiledsector.persistence.ShipRecords;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.ShipSections;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.StatBaseline;
import exiledsector.skills.skilleffect.SkillEffect;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullUpgradeModuleShareTest {

    private static final String PARENT_ID = "parent";
    private static final String MODULE_RECORD_ID = ShipRecords.moduleRecordId(PARENT_ID, "WS0001");

    @Test
    void everyHullItemLineReachesTheModuleInFullExceptThoseThatMisbehaveOnModules() {
        List<EffectContribution> parent = resolved(
                hullItem(ShipSection.ARMOR_PLATING, effect("HULL_PERCENT", 20f), effect("TOP_SPEED_PERCENT", 10f), effect("VENT_RATE_PERCENT", 15f)),
                EffectContribution.scaledPermanent("node", "node_", List.of(effect("HULL_PERCENT", 7f))));

        Map<SkillEffect, Float> moduleTotals = HullUpgradeEffectSource.moduleTotals(parent, HullSize.CAPITAL_SHIP, HullSize.CAPITAL_SHIP);

        assertEquals(Map.of(SkillEffect.byName("HULL_PERCENT"), 20f, SkillEffect.byName("TOP_SPEED_PERCENT"), 10f), moduleTotals);
    }

    private static float steppedHullMult(float lowTechAffinity) {
        return AffinitySteps.bonuses(Map.of(SkillEffect.byName("LOW_TECH_AFFINITY_FLAT"), lowTechAffinity)).stream()
                .filter(bonus -> bonus.effect() == SkillEffect.byName("HULL_MULT")).map(SkillTypeEffect::magnitude).reduce(0f, Float::sum);
    }

    @Test
    void aModuleWithItsOwnHullItemsGetsTheirLinesAndAffinityBonusesButNotWhatMisbehavesOnModules() {
        List<EffectContribution> moduleItems = List.of(
                hullItem(ShipSection.CREW_QUARTERS, effect("LOW_TECH_AFFINITY_FLAT", 5f), effect("VENT_RATE_PERCENT", 15f)),
                hullItem(ShipSection.ARMOR_PLATING, effect("HULL_PERCENT", 20f)));

        Map<SkillEffect, Float> moduleTotals = HullUpgradeEffectSource.ownModuleTotals(moduleItems, StatBaseline.NONE, DiminishingReturns.OFF);

        assertEquals(20f, moduleTotals.get(SkillEffect.byName("HULL_PERCENT")), 1e-4f);
        assertEquals(steppedHullMult(5f), moduleTotals.get(SkillEffect.byName("HULL_MULT")), 1e-4f);
        assertFalse(moduleTotals.containsKey(SkillEffect.byName("VENT_RATE_PERCENT")));
        assertFalse(moduleTotals.containsKey(SkillEffect.byName("LOW_TECH_AFFINITY_FLAT")));
    }

    @Test
    void aModuleInheritsEverythingButTheAuraLineOfAnAuraHullItemAndKeepsAnAuraSocketedOnItself() {
        EffectContribution auraItem = hullItem(ShipSection.BRIDGE, effect("ELECTRONIC_WARFARE", 1f), effect("MALFUNCTION_AURA_PERCENT", 5f));
        EffectContribution armorItem = hullItem(ShipSection.ARMOR_PLATING, effect("HULL_PERCENT", 20f));

        Map<SkillEffect, Float> sharedTotals = HullUpgradeEffectSource.moduleTotals(resolved(auraItem, armorItem), HullSize.CRUISER, HullSize.CRUISER);
        Map<SkillEffect, Float> ownTotals = HullUpgradeEffectSource.ownModuleTotals(List.of(auraItem, armorItem), StatBaseline.NONE, DiminishingReturns.OFF);
        List<EffectContribution> moduleTree = HullUpgradeEffectSource.withoutEffectsModulesCannotUse(List.of(auraItem, armorItem));

        assertEquals(Map.of(SkillEffect.byName("HULL_PERCENT"), 20f, SkillEffect.byName("ELECTRONIC_WARFARE"), 1f), sharedTotals);
        assertEquals(List.of(List.of(effect("ELECTRONIC_WARFARE", 1f)), List.of(effect("HULL_PERCENT", 20f))),
                moduleTree.stream().map(EffectContribution::effects).toList());
        assertEquals(Map.of(SkillEffect.byName("HULL_PERCENT"), 20f, SkillEffect.byName("ELECTRONIC_WARFARE"), 1f,
                SkillEffect.byName("MALFUNCTION_AURA_PERCENT"), 5f), ownTotals);
    }

    @Test
    void switchingModuleHullItemsOffEmptiesOnlyModuleRecords() {
        ShipSkillData moduleRecord = new ShipSkillData();
        moduleRecord.grantUnlockedSection("bridge");
        moduleRecord.installInSection("bridge", "module_item");
        ShipSkillData shipRecord = new ShipSkillData();
        shipRecord.grantUnlockedSection("bridge");
        shipRecord.installInSection("bridge", "ship_item");

        ModuleHullItems.returnToStorage(Map.of(MODULE_RECORD_ID, moduleRecord, PARENT_ID, shipRecord), Mockito.mock(ItemStore.class));

        assertTrue(moduleRecord.getSectionItems().isEmpty());
        assertTrue(moduleRecord.isSectionUnlocked("bridge"));
        assertEquals(Map.of("bridge", "ship_item"), shipRecord.getSectionItems());
    }

    private static List<EffectContribution> resolved(EffectContribution... contributions) {
        return EffectTotals.of(List.of(contributions), 1f).contributions();
    }

    private static EffectContribution hullItem(ShipSection section, SkillTypeEffect... effects) {
        return EffectContribution.scaledPermanent(new HullItemOrigin(new ShipSections.UnlockedSection(section, null, null)),
                "item_", List.of(effects));
    }

    private static SkillTypeEffect effect(String name, float magnitude) {
        return new SkillTypeEffect(SkillEffect.byName(name), magnitude);
    }
}
